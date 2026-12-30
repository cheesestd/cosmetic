package dev.cheesecosmetic.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.cheesecosmetic.data.CatalogItem;
import dev.cheesecosmetic.data.CatalogParser;
import dev.cheesecosmetic.data.CosmeticCatalog;
import dev.cheesecosmetic.data.CosmeticSet;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class LocalDev {
    public static final String LOC = "loc:";
    public static final String[] DEMO_IDS = {"KING_CROWN", "ANGEL_WINGS", "FIRE_SWORD", "ASTRAL_MAGIC"};
    public static final int MAX_ASSET_BYTES = 8 * 1024 * 1024;

    private LocalDev() {
    }

    public static boolean isLoc(String assetId) {
        return assetId != null && assetId.startsWith(LOC);
    }

    public static Path localAssetPath(Path root, String assetId) {
        if (root == null || assetId == null || !assetId.startsWith(LOC)) return null;
        String rel = assetId.substring(LOC.length()).replace('\\', '/');
        if (rel.isEmpty() || rel.contains("..")) return null;
        try {
            Path base = root.toAbsolutePath().normalize();
            Path resolved = base.resolve(rel).normalize();
            if (!resolved.startsWith(base)) return null;
            return Files.isRegularFile(resolved) ? resolved : null;
        } catch (Exception e) {
            return null;
        }
    }

    public static byte[] readLimited(Path file, int maxBytes) throws IOException {
        if (file == null || !Files.isRegularFile(file)) return null;
        long size = Files.size(file);
        if (size > maxBytes) throw new IOException("asset too large");
        return Files.readAllBytes(file);
    }

    public static CosmeticCatalog loadCatalog(Path root) throws IOException {
        Path catalogFile = root.resolve("catalog.json");
        String json = Files.readString(catalogFile, StandardCharsets.UTF_8);
        JsonElement rootEl = JsonParser.parseString(json);
        if (!rootEl.isJsonObject()) return CosmeticCatalog.empty();
        JsonElement itemsEl = rootEl.getAsJsonObject().get("items");
        if (itemsEl == null || !itemsEl.isJsonArray()) return CosmeticCatalog.empty();
        List<CatalogItem> items = new ArrayList<>();
        for (JsonElement el : itemsEl.getAsJsonArray()) {
            if (el == null || !el.isJsonObject()) continue;
            try {
                JsonObject raw = el.getAsJsonObject();
                CatalogItem item = isApiItem(raw) ? CatalogParser.parseItem(raw) : convertMillida(root, raw);
                if (item != null) items.add(item);
            } catch (Exception ignored) {

            }
        }
        return new CosmeticCatalog(items);
    }

    private static boolean isApiItem(JsonObject raw) {

        return raw.has("modelAsset") || raw.has("textureAsset") || raw.has("maskAssets") || raw.has("glowAsset") || raw.has("emissiveAsset");
    }

    private static String locIfExists(Path root, String relative) {
        Path file = root.resolve(relative.replace('\\', '/')).normalize();
        if (!file.startsWith(root.normalize())) return null;
        return Files.isRegularFile(file) ? LOC + relative.replace('\\', '/') : null;
    }

    private static String safeId(String id) {
        if (id == null || id.isEmpty()) return null;
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '.';
            if (!ok) return null;
        }
        if (id.contains("..")) return null;
        return id;
    }

    private static CatalogItem convertMillida(Path root, JsonObject raw) {
        String id = CatalogParser.text(raw, "id");
        String slot = CatalogParser.text(raw, "slot");
        if (safeId(id) == null || slot.isEmpty()) return null;
        String name = CatalogParser.text(raw, "name");
        if (name.isEmpty()) name = id;

        String baseTexture = locIfExists(root, "cosmetics/textures/" + id + ".png");
        String baseGlow = locIfExists(root, "emissive/" + id + ".png");

        List<CatalogItem.Variant> variants = new ArrayList<>();
        JsonElement variantsEl = raw.get("variants");
        if (variantsEl != null && variantsEl.isJsonArray()) {
            for (JsonElement variantEl : variantsEl.getAsJsonArray()) {
                if (variantEl == null || !variantEl.isJsonObject()) continue;
                JsonObject v = variantEl.getAsJsonObject();
                String vName = CatalogParser.text(v, "name");
                if (vName.isEmpty() || safeId(vName) == null) continue;
                String tex = locIfExists(root, "cosmetics/textures/" + id + "_" + vName + ".png");
                if (tex == null) tex = baseTexture;
                String glow = locIfExists(root, "emissive/" + id + "_" + vName + ".png");
                if (glow == null) glow = baseGlow;
                variants.add(new CatalogItem.Variant(
                    vName,
                    CatalogParser.str(v, "title"),
                    CatalogParser.str(v, "color"),
                    tex,
                    glow,
                    CatalogParser.str(v, "preview"),
                    CatalogParser.str(v, "rarity"),
                    CatalogParser.str(v, "code"),
                    CatalogParser.number(v, "price")
                ));
            }
        }
        String textureAsset = baseTexture;
        if (textureAsset == null && !variants.isEmpty()) {
            for (CatalogItem.Variant variant : variants) {
                if (variant.textureAsset != null) {
                    textureAsset = variant.textureAsset;
                    break;
                }
            }
        }
        if (textureAsset == null) return null;

        Map<String, String> maskAssets = new LinkedHashMap<>();
        JsonElement masksEl = raw.get("masks");
        if (masksEl != null && masksEl.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : masksEl.getAsJsonObject().entrySet()) {
                String key = entry.getKey().trim().toLowerCase(Locale.ROOT);
                if (key.isEmpty()) continue;
                String mask = locIfExists(root, "masks/" + id + "_" + key + ".png");
                if (mask != null) maskAssets.put(key, mask);
            }
        }

        Set<String> hidesArmor = new LinkedHashSet<>();
        boolean hidesAllArmor = false;
        JsonElement armorEl = raw.get("hidesArmor");
        if (armorEl != null && armorEl.isJsonArray()) {
            for (JsonElement slotEl : armorEl.getAsJsonArray()) {
                if (slotEl != null && slotEl.isJsonPrimitive()) hidesArmor.add(slotEl.getAsString().trim().toUpperCase(Locale.ROOT));
            }
        } else if (armorEl != null && armorEl.isJsonPrimitive() && armorEl.getAsJsonPrimitive().isBoolean()) {
            hidesAllArmor = armorEl.getAsBoolean();
        }

        return new CatalogItem(
            id, name, slot,
            CatalogParser.str(raw, "rarity"),
            CatalogParser.str(raw, "model"),
            CatalogParser.str(raw, "animation"),
            null,
            textureAsset,
            baseGlow,
            CatalogParser.str(raw, "side"),
            CatalogParser.str(raw, "baseId"),
            CatalogParser.str(raw, "access"),
            CatalogParser.str(raw, "channel"),
            maskAssets,
            CatalogParser.hides(raw.get("hides")),
            CatalogParser.tags(raw.get("tags")),
            variants,
            CatalogParser.bool(raw, "development", false),
            CatalogParser.bool(raw, "hidesHelmet", false),
            hidesAllArmor,
            hidesArmor,
            CatalogParser.bool(raw, "staffOnly", false),
            CatalogParser.str(raw, "preview")
        );
    }

    public static byte[] loadModel(Path root, String modelId) {
        String safe = safeId(modelId);
        if (root == null || safe == null) return null;
        String[] candidates = {
            "cache/models/" + safe + ".json",
            "models/" + safe + ".json",
            "cosmetics/models/" + safe + ".json"
        };
        for (String candidate : candidates) {
            Path file = root.resolve(candidate).normalize();
            if (!file.startsWith(root.normalize())) continue;
            try {
                if (Files.isRegularFile(file)) return readLimited(file, 4 * 1024 * 1024);
            } catch (IOException ignored) {
                return null;
            }
        }
        return null;
    }

    public static Map<String, CosmeticSet> loadEquipped(Path file, long now) throws IOException {
        if (file == null || !Files.isRegularFile(file)) return null;
        long size = Files.size(file);
        if (size > 4 * 1024 * 1024) throw new IOException("equipped too large");
        String json = Files.readString(file, StandardCharsets.UTF_8);
        return CatalogParser.parseEquipped(JsonParser.parseString(json), now);
    }

    public static List<CosmeticSet.WornItem> demoOutfit(CosmeticCatalog catalog) {
        List<CosmeticSet.WornItem> out = new ArrayList<>();
        for (String id : DEMO_IDS) {
            CatalogItem item = catalog.find(id);
            if (item != null) out.add(new CosmeticSet.WornItem(item.id, item.slot, null));
        }
        return out;
    }
}
