package dev.cheesecosmetic.client;

import dev.cheesecosmetic.Log;
import dev.cheesecosmetic.net.ApiClient;
import dev.cheesecosmetic.net.ApiException;
import dev.cheesecosmetic.net.Epa;
import dev.cheesecosmetic.net.Envelope;
import dev.cheesecosmetic.net.HttpTransport;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public final class AssetLoader {
    private static final int MEM_CAPACITY = 96;

    private final boolean local;
    private final Path localRoot;
    private final ApiClient api;
    private final String token;
    private final byte[] tokenBytes;
    private final Path assetCacheDir;

    private final LinkedHashMap<String, byte[]> memory = new LinkedHashMap<>(128, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, byte[]> eldest) {
            return size() > MEM_CAPACITY;
        }
    };

    public AssetLoader(boolean local, Path localRoot, ApiClient api, String token, Path cacheDir) {
        this.local = local;
        this.localRoot = localRoot;
        this.api = api;
        this.token = token;
        this.tokenBytes = token == null ? new byte[0] : token.getBytes(StandardCharsets.UTF_8);
        this.assetCacheDir = cacheDir == null ? null : cacheDir.resolve("assets");
    }

    public boolean local() {
        return local;
    }

    public Path localRoot() {
        return localRoot;
    }

    public Path assetCacheDir() {
        return assetCacheDir;
    }

    public synchronized byte[] memory(String assetId) {
        return memory.get(assetId);
    }

    private synchronized void remember(String assetId, byte[] bytes) {
        memory.put(assetId, bytes);
    }

    public synchronized void clearMemory() {
        memory.clear();
    }

    private static String diskKey(String assetId) {
        if (Epa.validAssetId(assetId)) return assetId.toLowerCase(java.util.Locale.ROOT);
        return Epa.sha256Hex(assetId.getBytes(StandardCharsets.UTF_8));
    }

    private Path cacheFile(String assetId) {
        return assetCacheDir == null ? null : assetCacheDir.resolve(diskKey(assetId) + ".bin");
    }

    private Path shaFile(String assetId) {
        return assetCacheDir == null ? null : assetCacheDir.resolve(diskKey(assetId) + ".sha");
    }

    public byte[] load(String assetId) throws ApiException {
        if (assetId == null || assetId.isBlank()) throw new ApiException(ApiException.Kind.FORMAT, "empty asset id");
        byte[] hit = memory(assetId);
        if (hit != null) return hit;

        if (local) {
            byte[] bytes = loadLocal(assetId);
            if (bytes == null) throw new ApiException(ApiException.Kind.FORMAT, "local asset missing: " + shortId(assetId));
            if (bytes.length > HttpTransport.MAX_ASSET) throw new ApiException(ApiException.Kind.TOO_LARGE, "asset too large");
            remember(assetId, bytes);
            return bytes;
        }

        if (!Epa.validAssetId(assetId)) throw new ApiException(ApiException.Kind.FORMAT, "invalid asset id");
        String id = assetId.toLowerCase(java.util.Locale.ROOT);

        byte[] cached = readDisk(id);
        if (cached != null) {
            remember(id, cached);
            return cached;
        }

        byte[] plain = fetchRemote(id);
        writeDisk(id, plain);
        remember(id, plain);
        return plain;
    }

    private byte[] loadLocal(String assetId) {
        if (localRoot == null) return null;
        try {
            if (LocalDev.isLoc(assetId)) {
                Path file = LocalDev.localAssetPath(localRoot, assetId);
                return file == null ? null : LocalDev.readLimited(file, LocalDev.MAX_ASSET_BYTES);
            }
            if (Epa.validAssetId(assetId)) {
                String id = assetId.toLowerCase(java.util.Locale.ROOT);
                String[] candidates = {"assets/" + id, "assets/" + id + ".bin", "assets/" + id + ".png", "cache/assets/" + id + ".bin"};
                for (String candidate : candidates) {
                    Path file = localRoot.resolve(candidate).normalize();
                    if (!file.startsWith(localRoot.normalize())) continue;
                    if (Files.isRegularFile(file)) return LocalDev.readLimited(file, LocalDev.MAX_ASSET_BYTES);
                }
            }
        } catch (Exception ignored) {
            return null;
        }
        return null;
    }

    private byte[] fetchRemote(String assetId) throws ApiException {
        if (api == null) throw new ApiException(ApiException.Kind.NETWORK, "api unavailable");
        Envelope envelope;
        try {
            envelope = api.getEnvelope(token, assetId);
        } catch (ApiException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ApiException(ApiException.Kind.FORMAT, "envelope request failed", e);
        }
        if (envelope.bytes() > HttpTransport.MAX_ASSET) throw new ApiException(ApiException.Kind.TOO_LARGE, "asset too large");
        if (!api.transport().cdnAllowed(envelope.url())) throw new ApiException(ApiException.Kind.BLOCKED_HOST, "asset host is not allowed");
        byte[] container = api.fetchContainer(envelope.url());
        try {
            byte[] plain = Epa.decryptAsset(tokenBytes, assetId, envelope, container);
            if (plain.length > HttpTransport.MAX_ASSET) throw new ApiException(ApiException.Kind.TOO_LARGE, "asset too large");
            return plain;
        } catch (Epa.EpaException e) {
            throw new ApiException(ApiException.Kind.FORMAT, "asset decrypt failed: " + e.getMessage());
        }
    }

    private byte[] readDisk(String id) {
        Path file = cacheFile(id);
        if (file == null || !Files.isRegularFile(file)) return null;
        try {
            long size = Files.size(file);
            if (size <= 0 || size > HttpTransport.MAX_ASSET) {
                Files.deleteIfExists(file);
                return null;
            }
            byte[] bytes = Files.readAllBytes(file);
            Path sha = shaFile(id);
            if (sha != null && Files.isRegularFile(sha)) {
                String expected = Files.readString(sha, StandardCharsets.UTF_8).trim();
                if (!expected.isEmpty() && !Epa.sha256Equals(bytes, expected)) {
                    Files.deleteIfExists(file);
                    return null;
                }
            }
            return bytes;
        } catch (IOException e) {
            return null;
        }
    }

    private void writeDisk(String id, byte[] bytes) {
        Path file = cacheFile(id);
        if (file == null) return;
        try {
            Files.createDirectories(assetCacheDir);
            Path tmp = file.resolveSibling(file.getFileName().toString() + ".tmp");
            Files.write(tmp, bytes);
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
            Path sha = shaFile(id);
            if (sha != null) Files.writeString(sha, Epa.sha256Hex(bytes), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            Log.debug("cheesecosmetic: cannot write asset cache file");
        }
    }

    public static String shortId(String assetId) {
        if (assetId == null) return "";
        return assetId.length() <= 48 ? assetId : assetId.substring(0, 48);
    }

    public synchronized void forget(String assetId) {
        memory.remove(assetId);
    }

    public synchronized int memorySize() {
        return memory.size();
    }

    public synchronized void trim(int keep) {
        Iterator<Map.Entry<String, byte[]>> it = memory.entrySet().iterator();
        while (memory.size() > keep && it.hasNext()) {
            it.next();
            it.remove();
        }
    }
}
