package dev.cheesecosmetic.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.cheesecosmetic.Log;
import dev.cheesecosmetic.data.CatalogParser;
import dev.cheesecosmetic.data.CosmeticCatalog;
import dev.cheesecosmetic.data.CosmeticSet;
import dev.cheesecosmetic.data.EffectParser;
import dev.cheesecosmetic.net.ApiClient;
import dev.cheesecosmetic.net.ApiException;
import dev.cheesecosmetic.net.HttpTransport;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class CosmeticService {
    public enum State {DISABLED, ACTIVE, REJECTED}

    public static final long SELF_POLL_MS = 5_000;
    public static final long OTHER_POLL_MS = 10_000;
    public static final int NEARBY_RADIUS = 64;
    private static final int MAX_BATCH = 100;

    public static final class Params {
        public Path configDir;
        public Path gameDir;
        public String apiRoot;
        public String token;
        public boolean localMode;
        public Path localRoot;
        public Path localEquippedFile;
        public boolean demoCosmetics;
        public int cacheMinutes = 60;
        public boolean dev;
        public String lang = "en";
    }

    private final Params params;
    private final Path cacheDir;
    private final Path modelsDir;
    private final Path catalogFile;
    private final Path etagFile;
    private final Path fetchedFile;
    private final ApiClient api;
    private final AssetLoader assets;

    private volatile State state;
    private volatile CosmeticCatalog catalog = CosmeticCatalog.empty();
    private volatile boolean catalogLoaded;
    private volatile long catalogFetchedAt;
    private volatile String catalogEtag;
    private volatile boolean catalogOfflineWarned;

    private final Map<UUID, CosmeticSet> sets = new ConcurrentHashMap<>();
    private final Set<UUID> lastNearby = ConcurrentHashMap.newKeySet();
    private volatile ExecutorService worker;
    private final AtomicInteger threadSeq = new AtomicInteger();
    private final Runnable sessionStopHook;

    private final AtomicBoolean equippedInFlight = new AtomicBoolean();
    private final AtomicBoolean catalogInFlight = new AtomicBoolean();
    private final AtomicBoolean effectsInFlight = new AtomicBoolean();
    private volatile Map<String, String> effectStyles = Map.of();
    private long lastSelfRequest;
    private long lastOthersRequest;
    private long lastEffectsRequest;
    private boolean forceSelf = true;
    private boolean forceOthers = true;
    private boolean forceEffects = true;
    private boolean effectsWarned;
    private double backoffUntil;
    private int errorStreak;
    private volatile boolean wasRejectedNotified;

    public CosmeticService(Params params, State initialState, Runnable sessionStopHook) {
        this.params = params;
        this.state = initialState;
        this.sessionStopHook = sessionStopHook == null ? () -> {} : sessionStopHook;
        this.cacheDir = params.configDir.resolve("cheesecosmetic").resolve("cache");
        this.modelsDir = cacheDir.resolve("models");
        this.catalogFile = cacheDir.resolve("catalog.json");
        this.etagFile = cacheDir.resolve("catalog.etag");
        this.fetchedFile = cacheDir.resolve("catalog.fetched");
        ApiClient client = null;
        String token = "";
        if (!params.localMode && initialState == State.ACTIVE) {
            try {
                HttpTransport transport = new HttpTransport(params.apiRoot, params.dev, dev.cheesecosmetic.net.UserAgent.VALUE);
                client = new ApiClient(transport);
                token = params.token;
            } catch (RuntimeException e) {
                Log.warnOnce("api-root", "cheesecosmetic: invalid EPOCH_API_BASE / apiRoot, cosmetics disabled for this session");
                this.state = State.DISABLED;
            }
        }
        this.api = client;
        this.assets = new AssetLoader(params.localMode, params.localRoot, client, token, cacheDir);
    }

    public State state() {
        return state;
    }

    public boolean active() {
        return state == State.ACTIVE;
    }

    public boolean rejected() {
        return state == State.REJECTED;
    }

    public boolean wasRejectedNotified() {
        return wasRejectedNotified;
    }

    public void markRejectedNotified() {
        wasRejectedNotified = true;
    }

    public Params params() {
        return params;
    }

    public Path cacheDir() {
        return cacheDir;
    }

    public Path modelsDir() {
        return modelsDir;
    }

    public AssetLoader assets() {
        return assets;
    }

    public ApiClient api() {
        return api;
    }

    public CosmeticCatalog catalog() {
        return catalog;
    }

    public boolean catalogLoaded() {
        return catalogLoaded;
    }

    public Path localRoot() {
        return params.localRoot;
    }

    public boolean localMode() {
        return params.localMode;
    }

    public String token() {
        return params.token;
    }

    public CosmeticSet set(UUID uuid) {
        if (uuid == null) return CosmeticSet.EMPTY;
        CosmeticSet set = sets.get(uuid);
        return set == null ? CosmeticSet.EMPTY : set;
    }

    public boolean hasCosmetics(UUID uuid) {
        CosmeticSet set = sets.get(uuid);
        return set != null && !set.isEmpty();
    }

    public void removePlayer(UUID uuid) {
        if (uuid == null) return;
        sets.remove(uuid);
        lastNearby.remove(uuid);
    }

    public void clearPlayersExcept(UUID keep) {
        sets.keySet().removeIf(uuid -> !uuid.equals(keep));
        lastNearby.removeIf(uuid -> !uuid.equals(keep));
    }

    public int trackedPlayers() {
        return sets.size();
    }

    public void submit(Runnable task) {
        ExecutorService executor = worker;
        if (executor == null || executor.isShutdown()) return;
        try {
            executor.execute(() -> {
                try {
                    task.run();
                } catch (Throwable t) {
                    Log.debug("cheesecosmetic: worker task failed: {}", t.getClass().getSimpleName());
                }
            });
        } catch (RuntimeException ignored) {

        }
    }

    public synchronized void startSession() {
        if (state != State.ACTIVE) return;
        if (worker != null && !worker.isShutdown()) return;
        forceSelf = true;
        forceOthers = true;
        forceEffects = true;
        backoffUntil = 0;
        errorStreak = 0;
        lastSelfRequest = 0;
        lastOthersRequest = 0;
        lastEffectsRequest = 0;
        effectsWarned = false;
        lastNearby.clear();
        ThreadFactory factory = runnable -> {
            Thread thread = new Thread(runnable, "cheesecosmetic-worker-" + threadSeq.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
        worker = Executors.newSingleThreadExecutor(factory);
        submit(() -> {
            if (params.localMode) loadLocalCatalog();
            else initialCatalogLoad();
        });
    }

    public synchronized void stopSession() {
        ExecutorService executor = worker;
        worker = null;
        if (executor != null) {
            executor.shutdownNow();
            try {
                executor.awaitTermination(250, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        sets.clear();
        lastNearby.clear();
        equippedInFlight.set(false);
        catalogInFlight.set(false);
        effectsInFlight.set(false);
        effectStyles = Map.of();
        forceEffects = true;
        lastEffectsRequest = 0;
        effectsWarned = false;
        errorStreak = 0;
        backoffUntil = 0;
        assets.clearMemory();
        if (sessionStopHook != null) sessionStopHook.run();
    }

    public void triggerImmediate() {
        forceSelf = true;
        forceOthers = true;
        forceEffects = true;
        backoffUntil = 0;
    }

    public void authRejected() {
        reject();
    }

    private void reject() {
        if (state == State.REJECTED) return;
        synchronized (this) {
            if (state == State.REJECTED) return;
            state = State.REJECTED;
            Log.warnOnce("cosmetic-auth", "cheesecosmetic: cosmetics disabled for this session (the cosmetics token was rejected)");
            ExecutorService executor = worker;
            worker = null;
            if (executor != null) executor.shutdownNow();
            sets.clear();
            effectStyles = Map.of();
            equippedInFlight.set(false);
            catalogInFlight.set(false);
            effectsInFlight.set(false);
        }
    }

    public String effectStyle(String kind) {
        if (kind == null) return null;
        return effectStyles.get(kind);
    }

    public Map<String, String> effectStyles() {
        return effectStyles;
    }

    public void ensureCatalog() {
        if (state != State.ACTIVE) return;
        long ttl = Math.max(1, params.cacheMinutes) * 60_000L;
        boolean stale = !catalogLoaded || catalogFetchedAt <= 0 || System.currentTimeMillis() - catalogFetchedAt > ttl;
        if (!stale) return;
        if (!catalogInFlight.compareAndSet(false, true)) return;
        submit(() -> {
            try {
                if (params.localMode) loadLocalCatalog();
                else initialCatalogLoad();
            } finally {
                catalogInFlight.set(false);
            }
        });
    }

    private void loadLocalCatalog() {
        Path root = params.localRoot;
        if (root == null) {
            Log.warnOnce("local-root-missing", "cheesecosmetic: demoCosmetics is on but no local asset folder was found");
            catalogLoaded = true;
            return;
        }
        try {
            CosmeticCatalog loaded = LocalDev.loadCatalog(root);
            catalog = loaded;
            catalogFetchedAt = System.currentTimeMillis();
            catalogLoaded = true;
            Log.info("cheesecosmetic: local catalog loaded ({} items) from {}", loaded.items().size(), root);
        } catch (Exception e) {
            catalogFetchedAt = System.currentTimeMillis();
            catalogLoaded = true;
            Log.warnOnce("local-catalog", "cheesecosmetic: cannot read local catalog.json ({})", e.getClass().getSimpleName());
        }
    }

    private void initialCatalogLoad() {
        if (api == null) return;
        if (!catalogLoaded) readCatalogDisk();
        // Always revalidate on session start: server-side catalog renames must reach
        // clients even when the local disk cache is still within its TTL.
        refreshCatalog();
    }

    private void readCatalogDisk() {
        catalogLoaded = true;
        try {
            if (Files.isRegularFile(catalogFile)) {
                long size = Files.size(catalogFile);
                if (size > 0 && size <= HttpTransport.MAX_JSON) {
                    String json = Files.readString(catalogFile, StandardCharsets.UTF_8);
                    CosmeticCatalog parsed = CatalogParser.parseCatalog(json);
                    if (!parsed.isEmpty()) {
                        catalog = parsed;
                        catalogFetchedAt = Files.getLastModifiedTime(catalogFile).toMillis();
                    }
                }
            }
        } catch (Exception e) {
            Log.debug("cheesecosmetic: catalog disk cache unreadable");
        }
        try {
            if (Files.isRegularFile(etagFile)) catalogEtag = Files.readString(etagFile, StandardCharsets.UTF_8).trim();
        } catch (Exception ignored) {
        }
        try {
            if (Files.isRegularFile(fetchedFile)) {
                long value = Long.parseLong(Files.readString(fetchedFile, StandardCharsets.UTF_8).trim());
                if (value > 0) catalogFetchedAt = value;
            }
        } catch (Exception ignored) {
        }
    }

    private void refreshCatalog() {
        if (api == null) return;
        {
            ApiClient.CatalogResult result;
            try {
                result = api.getCatalog(params.token, params.lang, catalogEtag);
            } catch (ApiException e) {
                if (e.isAuth()) {
                    reject();
                    return;
                }
                if (!catalogOfflineWarned) {
                    catalogOfflineWarned = true;
                    Log.warn("cheesecosmetic: catalog is unavailable ({}), using the cached copy", e.kind);
                }

                catalogFetchedAt = System.currentTimeMillis() - Math.max(1, params.cacheMinutes) * 60_000L + 60_000L;
                return;
            }
            long now = System.currentTimeMillis();
            if (result.notModified()) {
                catalogFetchedAt = now;
                writeFetched(now);
                catalogLoaded = true;
                return;
            }
            String etag = result.etag();
            if (etag != null && etag.length() > 256) etag = null;

            String json = new String(result.body(), StandardCharsets.UTF_8);
            CosmeticCatalog parsed = CatalogParser.parseCatalog(json);
            if (parsed.isEmpty() && catalog.isEmpty()) {
                Log.warnOnce("catalog-empty", "cheesecosmetic: catalog response contained no usable items");
            } else {
                catalog = parsed;
            }
            catalogLoaded = true;
            catalogFetchedAt = now;
            catalogEtag = etag;
            catalogOfflineWarned = false;
            writeCatalogDisk(result.body(), etag, now);
        }
    }

    private void writeCatalogDisk(byte[] body, String etag, long now) {
        try {
            Files.createDirectories(cacheDir);
            Path tmp = catalogFile.resolveSibling("catalog.json.tmp");
            Files.write(tmp, body);
            try {
                Files.move(tmp, catalogFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                Files.move(tmp, catalogFile, StandardCopyOption.REPLACE_EXISTING);
            }
            if (etag != null && !etag.isEmpty()) Files.writeString(etagFile, etag, StandardCharsets.UTF_8);
            else Files.deleteIfExists(etagFile);
            writeFetched(now);
        } catch (Exception e) {
            Log.debug("cheesecosmetic: cannot write catalog cache");
        }
    }

    private void writeFetched(long now) {
        try {
            Files.createDirectories(cacheDir);
            Files.writeString(fetchedFile, Long.toString(now), StandardCharsets.UTF_8);

            Files.setLastModifiedTime(catalogFile, java.nio.file.attribute.FileTime.fromMillis(now));
        } catch (Exception ignored) {
        }
    }

    public static long nowMs() {
        return System.currentTimeMillis();
    }

    public void tick(UUID self, List<UUID> nearbyPlayers) {
        if (state != State.ACTIVE || self == null) return;
        ensureCatalog();
        long now = System.currentTimeMillis();
        ensureEffects(now);
        if (worker == null) return;
        double backoff = backoffUntil;
        if (now < backoff) return;
        if (equippedInFlight.get()) return;

        Set<UUID> nearbyNow = new HashSet<>();
        boolean nearbyChanged = false;
        if (nearbyPlayers != null) {
            for (UUID uuid : nearbyPlayers) {
                if (uuid == null || uuid.equals(self)) continue;
                if (nearbyNow.add(uuid) && !lastNearby.contains(uuid)) nearbyChanged = true;
            }
        }
        boolean selfDue = forceSelf || now - lastSelfRequest >= SELF_POLL_MS;
        boolean othersDue = forceOthers || nearbyChanged || now - lastOthersRequest >= OTHER_POLL_MS;
        if (!selfDue && !othersDue) return;

        List<UUID> batch = new ArrayList<>();
        boolean othersTruncated = false;
        if (selfDue) {
            batch.add(self);
            lastSelfRequest = now;
            forceSelf = false;
        }
        if (othersDue && nearbyPlayers != null) {
            int room = MAX_BATCH - batch.size();
            for (UUID uuid : nearbyPlayers) {
                if (uuid == null || uuid.equals(self)) continue;
                if (batch.size() >= MAX_BATCH) {
                    othersTruncated = true;
                    break;
                }
                if (!batch.contains(uuid)) batch.add(uuid);
            }
            if (!othersTruncated) {
                lastOthersRequest = now;
                forceOthers = false;
                lastNearby.clear();
                lastNearby.addAll(nearbyNow);
            }
        }
        if (batch.isEmpty()) return;
        if (!equippedInFlight.compareAndSet(false, true)) return;
        submit(() -> {
            try {
                pollEquipped(batch);
            } finally {
                equippedInFlight.set(false);
            }
        });
    }

    private void ensureEffects(long now) {
        if (state != State.ACTIVE || api == null || params.localMode) return;
        if (!(forceEffects || now - lastEffectsRequest >= SELF_POLL_MS)) return;
        if (!effectsInFlight.compareAndSet(false, true)) return;
        forceEffects = false;
        lastEffectsRequest = now;
        submit(() -> {
            try {
                pollEffects();
            } finally {
                effectsInFlight.set(false);
            }
        });
    }

    private void pollEffects() {
        if (state != State.ACTIVE || api == null) return;
        try {
            byte[] body = api.getEffects(params.token);
            Map<String, String> parsed = EffectParser.parseStyles(new String(body, StandardCharsets.UTF_8));
            effectStyles = parsed;
            effectsWarned = false;
        } catch (ApiException e) {
            if (e.isAuth()) {
                reject();
                return;
            }
            if (!effectsWarned) {
                effectsWarned = true;
                Log.warnOnce("effects-failed", "cheesecosmetic: equipped effects are unavailable ({})", e.kind);
            }
        } catch (RuntimeException e) {
            if (!effectsWarned) {
                effectsWarned = true;
                Log.warnOnce("effects-parse", "cheesecosmetic: equipped effects response could not be parsed");
            }
        }
    }

    private void pollEquipped(List<UUID> batch) {
        if (state != State.ACTIVE) return;
        long now = System.currentTimeMillis();
        if (params.localMode) {
            localEquipped(batch, now);
            return;
        }
        if (api == null) return;
        List<String> normalized = new ArrayList<>(batch.size());
        for (UUID uuid : batch) normalized.add(uuid.toString().toLowerCase(Locale.ROOT));
        try {
            byte[] body = api.postEquipped(params.token, normalized);
            JsonElement parsed = JsonParser.parseString(new String(body, StandardCharsets.UTF_8));
            Map<String, CosmeticSet> received = CatalogParser.parseEquipped(parsed, now);
            for (UUID uuid : batch) {
                CosmeticSet set = received.get(uuid.toString().toLowerCase(Locale.ROOT));
                if (set == null) set = new CosmeticSet(List.of(), now);
                sets.put(uuid, set);
            }
            errorStreak = 0;
            backoffUntil = 0;
        } catch (ApiException e) {
            if (e.isAuth()) {
                reject();
                return;
            }
            errorStreak++;
            long delay = Math.min(60_000L, 5_000L * (1L << Math.min(4, errorStreak - 1)));
            backoffUntil = now + delay;
            if (errorStreak == 1 || errorStreak == 4) {
                Log.warn("cheesecosmetic: equipped request failed ({}), retrying in {} s", e.kind, delay / 1000);
            }
        } catch (RuntimeException e) {
            errorStreak++;
            long delay = Math.min(60_000L, 5_000L * (1L << Math.min(4, errorStreak - 1)));
            backoffUntil = now + delay;
            if (errorStreak == 1) Log.warn("cheesecosmetic: equipped response could not be parsed, retrying in {} s", delay / 1000);
        }
    }

    private void localEquipped(List<UUID> batch, long now) {
        Map<String, CosmeticSet> fromFile = null;
        Path file = params.localEquippedFile;
        if (file != null) {
            try {
                fromFile = LocalDev.loadEquipped(file, now);
            } catch (Exception e) {
                Log.warnOnce("local-equipped", "cheesecosmetic: cannot read demo equipped file ({})", e.getClass().getSimpleName());
            }
        }
        for (UUID uuid : batch) {
            CosmeticSet set = null;
            if (fromFile != null) set = fromFile.get(uuid.toString().toLowerCase(Locale.ROOT));
            if (set == null && params.demoCosmetics) {
                List<CosmeticSet.WornItem> demo = LocalDev.demoOutfit(catalog);
                if (!demo.isEmpty()) set = CosmeticSet.of(demo, now);
            }
            sets.put(uuid, set == null ? new CosmeticSet(List.of(), now) : set);
        }
    }

    public int errorStreak() {
        return errorStreak;
    }

    public long backoffUntil() {
        return (long) backoffUntil;
    }

    public boolean inBackoff(long now) {
        return now < backoffUntil;
    }

    public static Path resolveLocalRoot(Path gameDir, String configured) {
        List<Path> candidates = new ArrayList<>();
        if (configured != null && !configured.isBlank()) {
            Path p = Path.of(configured);
            candidates.add(p);
            if (!p.isAbsolute() && gameDir != null) candidates.add(gameDir.resolve(configured));
        }
        if (gameDir != null) {
            candidates.add(gameDir.resolve("dev-bundle"));
            candidates.add(gameDir.resolve("cosmetic-source/assets/epoch"));
            candidates.add(gameDir.resolve("../cosmetic-source/assets/epoch"));
            candidates.add(gameDir.resolve("../launcher/cosmetic-source/assets/epoch"));
            candidates.add(gameDir.resolve("../../launcher/cosmetic-source/assets/epoch"));
            candidates.add(gameDir.resolve("../dev-bundle"));
        }
        candidates.add(Path.of("dev-bundle"));
        candidates.add(Path.of("cosmetic-source/assets/epoch"));
        for (Path candidate : candidates) {
            try {
                if (candidate != null && Files.isRegularFile(candidate.resolve("catalog.json"))) {
                    return candidate.toAbsolutePath().normalize();
                }
            } catch (Exception ignored) {
            }
        }
        if (configured != null && !configured.isBlank()) return Path.of(configured).toAbsolutePath().normalize();
        return null;
    }

    public Map<UUID, CosmeticSet> snapshotSets() {
        return new LinkedHashMap<>(sets);
    }
}
