package dev.cheesecosmetic.model;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.cheesecosmetic.Log;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Loads bundled Bedrock particle_effect definitions referenced by cosmetic models. */
public final class ParticleRepository {
    private static final String ROOT = "/assets/cheesecosmetic/particles/";
    private static final Map<String, String> INDEX = new LinkedHashMap<>();
    private static final Map<String, ParticleDefinition> CACHE = new ConcurrentHashMap<>();
    private static final Set<String> MISSING = ConcurrentHashMap.newKeySet();
    private static boolean indexLoaded;

    private ParticleRepository() {
    }

    private static synchronized void loadIndex() {
        if (indexLoaded) return;
        indexLoaded = true;
        try (InputStream in = ParticleRepository.class.getResourceAsStream(ROOT + "index.json")) {
            if (in == null) {
                Log.warnOnce("particles-index", "cheesecosmetic: bundled particle index is missing");
                return;
            }
            JsonElement root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            if (!root.isJsonObject()) return;
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject().entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null || !entry.getValue().isJsonPrimitive()) continue;
                String id = entry.getKey().trim().toLowerCase(Locale.ROOT);
                String file = entry.getValue().getAsString().trim();
                if (!id.isEmpty() && !file.isEmpty()) INDEX.put(id, file);
            }
        } catch (Throwable t) {
            Log.warnOnce("particles-index-fail", "cheesecosmetic: cannot read bundled particle index ({})", t.getClass().getSimpleName());
        }
    }

    public static ParticleDefinition get(String effectId) {
        if (effectId == null || effectId.isBlank()) return null;
        String id = effectId.trim().toLowerCase(Locale.ROOT);
        ParticleDefinition cached = CACHE.get(id);
        if (cached != null) return cached;
        if (MISSING.contains(id)) return null;
        loadIndex();
        String file = INDEX.get(id);
        if (file == null) {
            MISSING.add(id);
            return null;
        }
        synchronized (ParticleRepository.class) {
            cached = CACHE.get(id);
            if (cached != null) return cached;
            if (MISSING.contains(id)) return null;
            loadFile(file);
            cached = CACHE.get(id);
            if (cached == null) MISSING.add(id);
            return cached;
        }
    }

    private static void loadFile(String file) {
        if (file.contains("..") || file.contains("/") || file.contains("\\")) return;
        try (InputStream in = ParticleRepository.class.getResourceAsStream(ROOT + file)) {
            if (in == null) return;
            JsonElement root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            if (!root.isJsonObject()) return;
            JsonObject object = root.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null || !entry.getValue().isJsonObject()) continue;
                String key = entry.getKey().trim().toLowerCase(Locale.ROOT);
                ParticleDefinition def = ParticleDefinition.parse(key, entry.getValue().getAsJsonObject());
                if (def != null) CACHE.put(key, def);
            }
        } catch (Throwable t) {
            Log.warnOnce("particles-" + file, "cheesecosmetic: cannot read particle definition {} ({})", file, t.getClass().getSimpleName());
        }
    }
}
