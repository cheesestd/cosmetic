package dev.cheesecosmetic.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class CatalogParser {
    private CatalogParser() {
    }

    public static String str(JsonObject obj, String key) {
        if (obj == null) return null;
        JsonElement e = obj.get(key);
        if (e == null || e.isJsonNull() || !e.isJsonPrimitive()) return null;
        JsonPrimitive p = e.getAsJsonPrimitive();
        if (p.isString()) {
            String s = p.getAsString();
            return s.isEmpty() ? null : s;
        }
        if (p.isNumber()) return p.getAsString();
        return null;
    }

    public static String text(JsonObject obj, String key) {
        String s = str(obj, key);
        return s == null ? "" : s.trim();
    }

    public static boolean bool(JsonObject obj, String key, boolean def) {
        if (obj == null) return def;
        JsonElement e = obj.get(key);
        if (e == null || e.isJsonNull() || !e.isJsonPrimitive()) return def;
        JsonPrimitive p = e.getAsJsonPrimitive();
        if (p.isBoolean()) return p.getAsBoolean();
        if (p.isNumber()) return p.getAsDouble() != 0.0;
        if (p.isString()) return p.getAsString().equalsIgnoreCase("true");
        return def;
    }

    public static Double number(JsonObject obj, String key) {
        if (obj == null) return null;
        JsonElement e = obj.get(key);
        if (e == null || e.isJsonNull() || !e.isJsonPrimitive()) return null;
        try {
            return e.getAsJsonPrimitive().getAsDouble();
        } catch (Exception ignored) {
            return null;
        }
    }

    public static Map<String, String> stringMap(JsonObject obj, String key) {
        Map<String, String> out = new LinkedHashMap<>();
        if (obj == null) return out;
        JsonElement e = obj.get(key);
        if (e == null || !e.isJsonObject()) return out;
        for (Map.Entry<String, JsonElement> entry : e.getAsJsonObject().entrySet()) {
            JsonElement value = entry.getValue();
            if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) continue;
            String s = value.getAsString().trim();
            if (s.isEmpty()) continue;
            out.put(entry.getKey().toLowerCase(Locale.ROOT), s);
        }
        return out;
    }

    public static Map<String, List<String>> hides(JsonElement element) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        if (element == null || !element.isJsonObject()) return out;
        for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
            JsonElement value = entry.getValue();
            List<String> bones = new ArrayList<>();
            if (value != null && value.isJsonArray()) {
                for (JsonElement bone : value.getAsJsonArray()) {
                    if (bone != null && bone.isJsonPrimitive() && bone.getAsJsonPrimitive().isString()) {
                        String name = bone.getAsString().trim();
                        if (!name.isEmpty()) bones.add(name);
                    }
                }
            } else if (value != null && value.isJsonObject()) {
                for (Map.Entry<String, JsonElement> flag : value.getAsJsonObject().entrySet()) {
                    if (bool(value.getAsJsonObject(), flag.getKey(), false)) {
                        bones.add(flag.getKey().trim());
                    }
                }
            }
            if (!bones.isEmpty()) out.put(entry.getKey(), bones);
        }
        return out;
    }

    public static List<String> tags(JsonElement element) {
        List<String> out = new ArrayList<>();
        if (element != null && element.isJsonArray()) {
            for (JsonElement tag : element.getAsJsonArray()) {
                if (tag != null && tag.isJsonPrimitive() && tag.getAsJsonPrimitive().isString()) {
                    String s = tag.getAsString().trim();
                    if (!s.isEmpty()) out.add(s);
                }
            }
        }
        return out;
    }

    public static CosmeticCatalog parseCatalog(JsonElement root) {
        List<CatalogItem> items = new ArrayList<>();
        if (root != null && root.isJsonObject()) {
            JsonElement arr = root.getAsJsonObject().get("items");
            if (arr != null && arr.isJsonArray()) {
                for (JsonElement itemEl : arr.getAsJsonArray()) {
                    if (itemEl == null || !itemEl.isJsonObject()) continue;
                    CatalogItem item = parseItem(itemEl.getAsJsonObject());
                    if (item != null) items.add(item);
                }
            }
        }
        return new CosmeticCatalog(items);
    }

    public static CosmeticCatalog parseCatalog(String json) {
        try {
            return parseCatalog(JsonParser.parseString(json));
        } catch (Exception ignored) {
            return CosmeticCatalog.empty();
        }
    }

    public static CatalogItem parseItem(JsonObject obj) {
        String id = text(obj, "id");
        String slot = text(obj, "slot");
        if (id.isEmpty() || slot.isEmpty()) return null;
        String name = text(obj, "name");
        if (name.isEmpty()) name = id;

        String glowAsset = str(obj, "glowAsset");
        if (glowAsset == null) glowAsset = str(obj, "emissiveAsset");

        Map<String, String> maskAssets = stringMap(obj, "maskAssets");
        if (maskAssets.isEmpty()) {

            if (obj.has("masks") && obj.get("masks").isJsonObject()) {
                for (Map.Entry<String, JsonElement> entry : obj.getAsJsonObject("masks").entrySet()) {
                    JsonElement v = entry.getValue();
                    if (v == null || !v.isJsonPrimitive() || !v.getAsJsonPrimitive().isString()) continue;
                    String s = v.getAsString().trim();
                    if (s.isEmpty()) continue;
                    if (s.startsWith("loc:") || s.matches("[0-9a-fA-F]{32}")) {
                        maskAssets.put(entry.getKey().toLowerCase(Locale.ROOT), s);
                    }
                }
            }
        }

        boolean hidesHelmet = bool(obj, "hidesHelmet", false);
        boolean hidesAllArmor = false;
        Set<String> hidesArmor = new LinkedHashSet<>();
        JsonElement armorEl = obj.get("hidesArmor");
        if (armorEl != null && !armorEl.isJsonNull()) {
            if (armorEl.isJsonArray()) {
                for (JsonElement slotEl : armorEl.getAsJsonArray()) {
                    if (slotEl != null && slotEl.isJsonPrimitive() && slotEl.getAsJsonPrimitive().isString()) {
                        String s = slotEl.getAsString().trim().toUpperCase(Locale.ROOT);
                        if (!s.isEmpty()) hidesArmor.add(s);
                    }
                }
            } else if (armorEl.isJsonPrimitive()) {
                JsonPrimitive p = armorEl.getAsJsonPrimitive();
                if (p.isBoolean()) hidesAllArmor = p.getAsBoolean();
                else if (p.isString() && p.getAsString().equalsIgnoreCase("true")) hidesAllArmor = true;
            }
        }

        List<CatalogItem.Variant> variants = new ArrayList<>();
        JsonElement variantsEl = obj.get("variants");
        if (variantsEl != null && variantsEl.isJsonArray()) {
            Set<String> seen = new LinkedHashSet<>();
            for (JsonElement variantEl : variantsEl.getAsJsonArray()) {
                if (variantEl == null || !variantEl.isJsonObject()) continue;
                JsonObject v = variantEl.getAsJsonObject();
                String vName = text(v, "name");
                if (vName.isEmpty() || !seen.add(vName.toLowerCase(Locale.ROOT))) continue;
                String vGlow = str(v, "glowAsset");
                if (vGlow == null) vGlow = str(v, "emissiveAsset");
                variants.add(new CatalogItem.Variant(
                    vName,
                    str(v, "title"),
                    str(v, "color"),
                    str(v, "textureAsset"),
                    vGlow,
                    str(v, "preview"),
                    str(v, "rarity"),
                    str(v, "code"),
                    number(v, "price")
                ));
            }
        }

        return new CatalogItem(
            id,
            name,
            slot,
            str(obj, "rarity"),
            str(obj, "model"),
            str(obj, "animation"),
            str(obj, "modelAsset"),
            str(obj, "textureAsset"),
            glowAsset,
            str(obj, "side"),
            str(obj, "baseId"),
            str(obj, "access"),
            str(obj, "channel"),
            maskAssets,
            hides(obj.get("hides")),
            tags(obj.get("tags")),
            variants,
            bool(obj, "development", false),
            hidesHelmet,
            hidesAllArmor,
            hidesArmor,
            bool(obj, "staffOnly", false),
            str(obj, "preview")
        );
    }

    public static Map<String, CosmeticSet> parseEquipped(JsonElement root, long now) {
        Map<String, CosmeticSet> out = new HashMap<>();
        if (root == null || !root.isJsonObject()) return out;
        JsonElement playersEl = root.getAsJsonObject().get("players");
        if (playersEl == null || !playersEl.isJsonObject()) return out;
        for (Map.Entry<String, JsonElement> entry : playersEl.getAsJsonObject().entrySet()) {
            String uuid = normalizeUuid(entry.getKey());
            if (uuid == null) continue;
            List<CosmeticSet.WornItem> worn = new ArrayList<>();
            JsonElement listEl = entry.getValue();
            if (listEl != null && listEl.isJsonArray()) {
                for (JsonElement wornEl : listEl.getAsJsonArray()) {
                    if (wornEl == null || !wornEl.isJsonObject()) continue;
                    JsonObject w = wornEl.getAsJsonObject();
                    String id = text(w, "id");
                    String slot = text(w, "slot");
                    if (id.isEmpty() || slot.isEmpty()) continue;
                    String variant = str(w, "variant");
                    worn.add(new CosmeticSet.WornItem(id, slot, variant));
                }
            }
            out.put(uuid, CosmeticSet.of(worn, now));
        }
        return out;
    }

    public static String normalizeUuid(String raw) {
        if (raw == null) return null;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) return s;
        if (s.matches("[0-9a-f]{32}")) {
            return s.substring(0, 8) + "-" + s.substring(8, 12) + "-" + s.substring(12, 16) + "-" + s.substring(16, 20) + "-" + s.substring(20);
        }
        return null;
    }
}
