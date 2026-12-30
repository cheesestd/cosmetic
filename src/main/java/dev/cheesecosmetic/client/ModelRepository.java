package dev.cheesecosmetic.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.cheesecosmetic.Log;
import dev.cheesecosmetic.data.CatalogItem;
import dev.cheesecosmetic.model.Animation;
import dev.cheesecosmetic.model.Geometry;
import dev.cheesecosmetic.model.Rig;
import dev.cheesecosmetic.net.ApiException;
import dev.cheesecosmetic.net.HttpTransport;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class ModelRepository {
    public static final int MAX_FAILURES = 3;
    private static final int CAPACITY = 128;

    public record ReadyModel(Rig rig, Map<String, Animation.Clip> clips, int textureWidth, int textureHeight) {
    }

    private record DiskModel(byte[] bytes, boolean fromDisk) {
    }

    private final CosmeticService service;
    private final Map<String, ReadyModel> ready = new LinkedHashMap<>(128, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ReadyModel> eldest) {
            return size() > CAPACITY;
        }
    };
    private final Set<String> pending = ConcurrentHashMap.newKeySet();
    private final Map<String, Integer> failures = new ConcurrentHashMap<>();
    private final Set<String> blacklist = ConcurrentHashMap.newKeySet();

    public ModelRepository(CosmeticService service) {
        this.service = service;
    }

    public static boolean safeModelId(String id) {
        if (id == null || id.isEmpty() || id.length() > 96 || id.contains("..")) return false;
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '.';
            if (!ok) return false;
        }
        return true;
    }

    public static double cosmeticInflate(String slot) {
        if (slot == null) return 0.01;
        return switch (slot.toUpperCase(java.util.Locale.ROOT)) {
            case "PANTS" -> 0.01;
            case "TOP", "HEAD", "FACE" -> 0.02;
            case "BACK", "SKIRT", "WAIST", "EARS" -> 0.03;
            case "HAT", "FULL_BODY" -> 0.04;
            case "ACCESSORY", "ARMS", "SHOES", "HAND", "FEET", "SHOULDER", "SHOULDERS" -> 0.05;
            default -> 0.01;
        };
    }

    public static String key(String modelId, String slot, boolean slim) {
        return modelId + "|" + (slot == null ? "" : slot.toUpperCase(java.util.Locale.ROOT)) + "|" + (slim ? "slim" : "wide");
    }

    public void ensure(CatalogItem item, boolean slim) {
        if (item == null || item.model == null || !safeModelId(item.model)) return;
        if (blacklist.contains(item.model)) return;
        String key = key(item.model, item.slot, slim);
        synchronized (this) {
            if (ready.containsKey(key)) return;
        }
        if (!pending.add(key)) return;
        service.submit(() -> load(item, slim, key));
    }

    public ReadyModel get(CatalogItem item, boolean slim) {
        if (item == null || item.model == null) return null;
        synchronized (this) {
            return ready.get(key(item.model, item.slot, slim));
        }
    }

    public boolean isBlacklisted(String modelId) {
        return modelId != null && blacklist.contains(modelId);
    }

    private void load(CatalogItem item, boolean slim, String key) {
        String modelId = item.model;
        try {
            DiskModel model = readModelBytes(item, modelId);
            if (model.bytes() == null) throw new ApiException(ApiException.Kind.FORMAT, "empty model");
            if (model.bytes().length > HttpTransport.MAX_JSON) throw new ApiException(ApiException.Kind.TOO_LARGE, "model too large");
            JsonElement root = JsonParser.parseString(new String(model.bytes(), StandardCharsets.UTF_8));
            if (!root.isJsonObject()) throw new ApiException(ApiException.Kind.FORMAT, "model root is not an object");
            JsonObject obj = root.getAsJsonObject();
            JsonElement geom = obj.get("geometry");
            JsonElement slimEl = obj.get("geometrySlim");
            JsonElement use = geom;
            if (slim && slimEl != null && !slimEl.isJsonNull() && (slimEl.isJsonObject() || slimEl.isJsonArray())) use = slimEl;

            Geometry.Mesh mesh = null;
            if (use != null && !use.isJsonNull()) mesh = Geometry.readMesh(use, cosmeticInflate(item.slot));
            Map<String, Animation.Clip> clips = Animation.readAnimations(obj.get("animations"));
            boolean hasParticles = clips.values().stream().anyMatch(clip -> !clip.particles.isEmpty());
            boolean hasGeometry = mesh != null && !mesh.bones().isEmpty();
            if (!hasGeometry && !hasParticles) throw new ApiException(ApiException.Kind.FORMAT, "model has no geometry or particle effects");
            if (mesh == null) mesh = new Geometry.Mesh(0, 0, java.util.List.of());
            Rig rig = Rig.build(mesh);

            if (!model.fromDisk() && !service.localMode()) writeDisk(modelId, model.bytes());
            ReadyModel baked = new ReadyModel(rig, clips, mesh.textureWidth(), mesh.textureHeight());
            synchronized (this) {
                ready.put(key, baked);
            }
            failures.remove(modelId);
        } catch (ApiException e) {
            if (e.isAuth()) {
                service.authRejected();
                return;
            }
            failure(modelId, key, e);
        } catch (Throwable t) {
            failure(modelId, key, t);
        } finally {
            pending.remove(key);
        }
    }

    private void failure(String modelId, String key, Throwable error) {
        int count = failures.merge(modelId, 1, Integer::sum);
        if (count >= MAX_FAILURES) {
            blacklist.add(modelId);
            Log.warnOnce("model-black-" + modelId, "cheesecosmetic: model {} failed {} times and is skipped for this session", modelId, count);
        } else {
            Log.warnOnce("model-bad-" + modelId, "cheesecosmetic: model {} failed to load ({})", modelId, error.getClass().getSimpleName());
        }
        pending.remove(key);
    }

    private DiskModel readModelBytes(CatalogItem item, String modelId) throws ApiException {
        if (service.localMode()) {
            byte[] bytes = LocalDev.loadModel(service.localRoot(), modelId);
            if (bytes == null && item.modelAsset != null) bytes = service.assets().load(item.modelAsset);
            return new DiskModel(bytes, true);
        }
        Path file = diskFile(modelId);
        if (file != null) {
            try {
                if (Files.isRegularFile(file)) {
                    long size = Files.size(file);
                    if (size > 0 && size <= HttpTransport.MAX_JSON) {
                        return new DiskModel(Files.readAllBytes(file), true);
                    }
                }
            } catch (IOException ignored) {
            }
        }
        try {
            byte[] bytes = service.api().getModel(service.token(), modelId);
            return new DiskModel(bytes, false);
        } catch (ApiException e) {
            if (e.isAuth()) throw e;
            if (item.modelAsset != null && (e.isForbidden() || e.kind == ApiException.Kind.HTTP)) {
                byte[] bytes = service.assets().load(item.modelAsset);
                return new DiskModel(bytes, true);
            }
            throw e;
        }
    }

    private Path diskFile(String modelId) {
        if (!safeModelId(modelId)) return null;
        Path dir = service.modelsDir();
        return dir == null ? null : dir.resolve(modelId + ".json");
    }

    private void writeDisk(String modelId, byte[] bytes) {
        Path file = diskFile(modelId);
        if (file == null) return;
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName().toString() + ".tmp");
            Files.write(tmp, bytes);
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception ignored) {
        }
    }

    public synchronized void clear() {
        ready.clear();
        pending.clear();
        failures.clear();
        blacklist.clear();
    }
}
