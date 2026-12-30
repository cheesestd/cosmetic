package dev.cheesecosmetic.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.LinkedHashMap;
import java.util.Map;

public final class EffectParser {
    private EffectParser() {
    }

    public static Map<String, String> parseStyles(String json) {
        try {
            return parseStyles(JsonParser.parseString(json));
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    public static Map<String, String> parseStyles(JsonElement root) {
        Map<String, String> out = new LinkedHashMap<>();
        if (root == null || !root.isJsonObject()) return Map.of();
        JsonElement shelvesEl = root.getAsJsonObject().get("shelves");
        if (shelvesEl == null || !shelvesEl.isJsonArray()) return Map.of();
        for (JsonElement shelfEl : shelvesEl.getAsJsonArray()) {
            if (shelfEl == null || !shelfEl.isJsonObject()) continue;
            JsonObject shelf = shelfEl.getAsJsonObject();
            String kind = text(shelf, "kind");
            if (kind == null || kind.isEmpty()) continue;
            String equippedCode = text(shelf, "equipped");
            String style = null;
            JsonElement itemsEl = shelf.get("items");
            if (itemsEl != null && itemsEl.isJsonArray()) {
                JsonArray items = itemsEl.getAsJsonArray();
                for (JsonElement itemEl : items) {
                    if (itemEl == null || !itemEl.isJsonObject()) continue;
                    JsonObject item = itemEl.getAsJsonObject();
                    String code = text(item, "code");
                    boolean equipped = bool(item, "equipped") || (equippedCode != null && equippedCode.equals(code));
                    if (!equipped) continue;
                    String found = text(item, "style");
                    if (found != null && !found.isEmpty()) {
                        style = found;
                        break;
                    }
                }
            }
            if (style != null && !style.isEmpty()) out.put(kind, style);
        }
        return out.isEmpty() ? Map.of() : Map.copyOf(out);
    }

    private static String text(JsonObject obj, String key) {
        JsonElement e = obj.get(key);
        if (e == null || e.isJsonNull() || !e.isJsonPrimitive()) return null;
        String value = e.getAsString().trim();
        return value.isEmpty() ? null : value;
    }

    private static boolean bool(JsonObject obj, String key) {
        JsonElement e = obj.get(key);
        if (e == null || e.isJsonNull() || !e.isJsonPrimitive()) return false;
        return e.getAsJsonPrimitive().isBoolean() ? e.getAsBoolean() : e.getAsString().equalsIgnoreCase("true");
    }
}
