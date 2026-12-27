package dev.cheesecosmetic;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public final class CheeseCosmeticConfig {
    public static final String DEFAULT_API_ROOT = "https://api.cheesestd.xyz/v2";
    public static final String CONFIG_FILE = "cheesecosmetic.json";
    public static final String CACHE_DIR = "cheesecosmetic";

    public boolean enabled = true;
    public String apiRoot = DEFAULT_API_ROOT;
    public String token = "";
    public int cosmeticCacheMinutes = 60;
    public boolean demoCosmetics = false;
    public String demoDir = "";
    public String demoEquippedFile = "";

    public static CheeseCosmeticConfig defaults() {
        return new CheeseCosmeticConfig();
    }

    public static CheeseCosmeticConfig parse(JsonObject obj) {
        CheeseCosmeticConfig cfg = new CheeseCosmeticConfig();
        if (obj == null) return cfg;
        if (obj.has("enabled") && obj.get("enabled").isJsonPrimitive()) cfg.enabled = obj.get("enabled").getAsBoolean();
        String root = str(obj, "apiRoot");
        if (root != null && !root.isBlank()) cfg.apiRoot = root.trim();
        String token = str(obj, "token");
        if (token != null) cfg.token = token.trim();
        if (obj.has("cosmeticCacheMinutes") && obj.get("cosmeticCacheMinutes").isJsonPrimitive()) {
            try {
                int minutes = obj.get("cosmeticCacheMinutes").getAsInt();
                if (minutes > 0) cfg.cosmeticCacheMinutes = minutes;
            } catch (Exception ignored) {
            }
        }
        JsonElement demo = obj.get("demoCosmetics");
        if (demo != null && !demo.isJsonNull()) {
            if (demo.isJsonPrimitive() && demo.getAsJsonPrimitive().isBoolean()) {
                cfg.demoCosmetics = demo.getAsBoolean();
            } else if (demo.isJsonPrimitive() && demo.getAsJsonPrimitive().isString()) {
                String value = demo.getAsString().trim();
                if (!value.isEmpty()) {
                    cfg.demoDir = value;
                    cfg.demoCosmetics = true;
                }
            }
        }
        String equipped = str(obj, "demoEquippedFile");
        if (equipped != null) cfg.demoEquippedFile = equipped.trim();
        return cfg;
    }

    public static CheeseCosmeticConfig load(Path configFile) {
        try {
            if (Files.isRegularFile(configFile)) {
                String json = Files.readString(configFile, StandardCharsets.UTF_8);
                JsonElement parsed = JsonParser.parseString(json);
                if (parsed.isJsonObject()) return parse(parsed.getAsJsonObject());
            }
        } catch (Exception e) {
            Log.warnOnce("config.read", "cheesecosmetic: cannot read config/cheesecosmetic.json ({}), using defaults", e.getClass().getSimpleName());
        }
        return defaults();
    }

    private static String str(JsonObject obj, String key) {
        JsonElement e = obj.get(key);
        if (e == null || e.isJsonNull() || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) return null;
        return e.getAsString();
    }

    public CheeseCosmeticConfig copy() {
        CheeseCosmeticConfig c = new CheeseCosmeticConfig();
        c.enabled = enabled;
        c.apiRoot = apiRoot;
        c.token = token;
        c.cosmeticCacheMinutes = cosmeticCacheMinutes;
        c.demoCosmetics = demoCosmetics;
        c.demoDir = demoDir;
        c.demoEquippedFile = demoEquippedFile;
        return c;
    }

    public static final class Effective {
        public final boolean enabled;
        public final String apiRoot;
        public final String token;
        public final String tokenFrom;
        public final int cacheMinutes;
        public final boolean localMode;
        public final String localDir;
        public final String localEquippedFile;
        public final boolean demoCosmetics;

        Effective(boolean enabled, String apiRoot, String token, String tokenFrom, int cacheMinutes,
                  boolean localMode, String localDir, String localEquippedFile, boolean demoCosmetics) {
            this.enabled = enabled;
            this.apiRoot = apiRoot;
            this.token = token;
            this.tokenFrom = tokenFrom;
            this.cacheMinutes = cacheMinutes;
            this.localMode = localMode;
            this.localDir = localDir;
            this.localEquippedFile = localEquippedFile;
            this.demoCosmetics = demoCosmetics;
        }
    }

    public static boolean validToken(String token) {
        if (token == null) return false;
        String t = token.trim();
        if (t.length() < 32 || t.length() > 256) return false;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!hex) return false;
        }
        return true;
    }

    private static String env(Map<String, String> env, String... names) {
        if (env == null) return null;
        for (String name : names) {
            String value = env.get(name);
            if (value != null && !value.isBlank()) return value.trim();
        }
        return null;
    }

    public static Effective resolve(CheeseCosmeticConfig cfg, Map<String, String> env) {
        if (!cfg.enabled) {
            return new Effective(false, cfg.apiRoot, "", "disabled", cfg.cosmeticCacheMinutes, false, "", "", false);
        }
        String envRoot = env(env, "CHEESECOSMETIC_API_BASE", "EPOCH_API_BASE");
        String apiRoot = envRoot != null ? envRoot : cfg.apiRoot;
        if (apiRoot == null || apiRoot.isBlank()) apiRoot = DEFAULT_API_ROOT;

        String envToken = env(env, "CHEESECOSMETIC_TOKEN", "EPOCH_COSMETICS_TOKEN");
        String token;
        String tokenFrom;
        if (envToken != null) {
            token = envToken;
            tokenFrom = "env";
        } else {
            token = cfg.token == null ? "" : cfg.token.trim();
            tokenFrom = token.isEmpty() ? "none" : "config";
        }

        String envDir = env(env, "CHEESECOSMETIC_DIR", "EPOCH_COSMETICS_DIR");
        String localDir = envDir != null ? envDir : cfg.demoDir;
        String equipped = cfg.demoEquippedFile == null ? "" : cfg.demoEquippedFile.trim();
        boolean localMode = cfg.demoCosmetics || (localDir != null && !localDir.isBlank()) || !equipped.isEmpty();

        return new Effective(true, apiRoot, token, tokenFrom, cfg.cosmeticCacheMinutes, localMode,
            localDir == null ? "" : localDir, equipped, cfg.demoCosmetics);
    }

    public static String maskToken(String message) {
        return message == null ? "" : message;
    }
}
