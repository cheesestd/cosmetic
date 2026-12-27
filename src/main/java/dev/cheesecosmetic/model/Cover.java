package dev.cheesecosmetic.model;

import dev.cheesecosmetic.data.CatalogItem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class Cover {
    private Cover() {
    }

    public record PieceCover(Set<String> bones, String side) {
        public static final PieceCover EMPTY = new PieceCover(Set.of(), null);
    }

    public record CoverBone(String name, int parent, String side) {
    }

    private static final String[] SIDE_ORDER = {"left", "right", "front", "back"};
    private static final int MASK_SIZE = 64;
    private static final int DARK = 128;
    private static final double FULLY = 0.95;
    private static final double MOSTLY = 0.6;

    private record Rect(int x0, int y0, int x1, int y1) {
    }

    private static final class SkinPart {
        final String name;
        final Rect[] wide;
        final Rect[] slim;
        final boolean overlay;
        final String layer;

        SkinPart(String name, Rect[] wide, Rect[] slim, boolean overlay, String layer) {
            this.name = name;
            this.wide = wide;
            this.slim = slim;
            this.overlay = overlay;
            this.layer = layer;
        }

        Rect[] rects(boolean slimModel) {
            return slimModel && slim != null ? slim : wide;
        }
    }

    private static Rect r(int x0, int y0, int x1, int y1) {
        return new Rect(x0, y0, x1, y1);
    }

    private static final List<SkinPart> SKIN_PARTS = List.of(
        new SkinPart("HEAD", new Rect[]{r(8, 0, 24, 8), r(0, 8, 32, 16)}, null, false, "HAT"),
        new SkinPart("HAT", new Rect[]{r(40, 0, 56, 8), r(32, 8, 64, 16)}, null, true, null),
        new SkinPart("BODY", new Rect[]{r(20, 16, 36, 20), r(16, 20, 40, 32)}, null, false, "JACKET"),
        new SkinPart("JACKET", new Rect[]{r(20, 32, 36, 36), r(16, 36, 40, 48)}, null, true, null),
        new SkinPart("RIGHT_ARM", new Rect[]{r(44, 16, 52, 20), r(40, 20, 56, 32)},
            new Rect[]{r(44, 16, 50, 20), r(40, 20, 54, 32)}, false, "RIGHT_SLEEVE"),
        new SkinPart("RIGHT_SLEEVE", new Rect[]{r(44, 32, 52, 36), r(40, 36, 56, 48)},
            new Rect[]{r(44, 32, 50, 36), r(40, 36, 54, 48)}, true, null),
        new SkinPart("LEFT_ARM", new Rect[]{r(36, 48, 44, 52), r(32, 52, 48, 64)},
            new Rect[]{r(36, 48, 42, 52), r(32, 52, 46, 64)}, false, "LEFT_SLEEVE"),
        new SkinPart("LEFT_SLEEVE", new Rect[]{r(52, 48, 60, 52), r(48, 52, 64, 64)},
            new Rect[]{r(52, 48, 58, 52), r(48, 52, 62, 64)}, true, null),
        new SkinPart("RIGHT_LEG", new Rect[]{r(4, 16, 12, 20), r(0, 20, 16, 32)}, null, false, "RIGHT_PANTS"),
        new SkinPart("RIGHT_PANTS", new Rect[]{r(4, 32, 12, 36), r(0, 36, 16, 48)}, null, true, null),
        new SkinPart("LEFT_LEG", new Rect[]{r(20, 48, 28, 52), r(16, 52, 32, 64)}, null, false, "LEFT_PANTS"),
        new SkinPart("LEFT_PANTS", new Rect[]{r(4, 48, 12, 52), r(0, 52, 16, 64)}, null, true, null)
    );

    private static String normalise(String value) {
        if (value == null) return null;
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static Map<String, Set<String>> hideRules(CatalogItem item) {
        Map<String, Set<String>> out = new LinkedHashMap<>();
        if (item == null || item.hides == null) return out;
        for (Map.Entry<String, List<String>> entry : item.hides.entrySet()) {
            Set<String> names = new LinkedHashSet<>();
            for (String bone : entry.getValue()) {
                if (bone != null && !bone.trim().isEmpty()) names.add(bone.trim());
            }
            if (!names.isEmpty()) out.put(entry.getKey(), names);
        }
        return out;
    }

    public static Set<String> hiddenBones(List<CatalogItem> outfit, CatalogItem item) {
        String target = item.coverId();
        Set<String> bones = new LinkedHashSet<>();
        for (CatalogItem other : outfit) {
            if (other == null || other == item) continue;
            if (other.coverId().equals(target)) continue;
            Map<String, Set<String>> rules = hideRules(other);
            Set<String> direct = rules.get(target);
            if (direct == null) {
                for (Map.Entry<String, Set<String>> entry : rules.entrySet()) {
                    if (entry.getKey().equalsIgnoreCase(target)) {
                        direct = entry.getValue();
                        break;
                    }
                }
            }
            if (direct == null) continue;
            for (String bone : direct) bones.add(bone.toLowerCase(Locale.ROOT));
        }
        return bones;
    }

    public static PieceCover pieceCover(List<CatalogItem> outfit, CatalogItem item) {
        return new PieceCover(hiddenBones(outfit, item), item.side);
    }

    public static String chosenSide(Set<String> options, String worn, String declared) {
        if (options.isEmpty()) return null;
        String picked = normalise(worn);
        if (picked != null && options.contains(picked)) return picked;
        String fallback = normalise(declared);
        if (fallback != null && options.contains(fallback)) return fallback;
        for (String candidate : SIDE_ORDER) {
            if (options.contains(candidate)) return candidate;
        }
        return options.iterator().next();
    }

    public static boolean[] hiddenJoints(List<CoverBone> bones, PieceCover cover) {
        Set<String> options = new LinkedHashSet<>();
        for (CoverBone bone : bones) {
            String own = normalise(bone.side());
            if (own != null) options.add(own);
        }
        String side = chosenSide(options, null, cover != null ? cover.side() : null);
        boolean[] hidden = new boolean[bones.size()];
        for (int i = 0; i < bones.size(); i++) {
            CoverBone bone = bones.get(i);
            String own = normalise(bone.side());
            boolean byName = cover != null && cover.bones().contains(bone.name().toLowerCase(Locale.ROOT));
            boolean bySide = side != null && own != null && !own.equals(side);
            boolean byParent = bone.parent() >= 0 && bone.parent() < i && hidden[bone.parent()];
            hidden[i] = byName || bySide || byParent;
        }
        return hidden;
    }

    private static Map<String, String> maskMap(Map<String, String> source) {
        Map<String, String> masks = new LinkedHashMap<>();
        if (source == null) return masks;
        for (Map.Entry<String, String> entry : source.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) continue;
            String value = entry.getValue().trim();
            if (!value.isEmpty()) masks.put(entry.getKey().trim().toLowerCase(Locale.ROOT), value);
        }
        return masks;
    }

    private static String pickMask(Map<String, String> masks, boolean slim, String side) {
        if (masks.isEmpty()) return null;
        String model = slim ? "alex" : "steve";
        String other = slim ? "steve" : "alex";
        String wanted = normalise(side);

        if (wanted != null) {
            String exact = masks.get(model + "." + wanted);
            if (exact != null) return exact;
        }
        String direct = masks.get(model);
        if (direct != null) return direct;

        String prefix = model + ".";
        List<String> keys = new ArrayList<>();
        for (String key : masks.keySet()) {
            if (key.startsWith(prefix)) keys.add(key);
        }
        keys.sort(String::compareTo);
        if (!keys.isEmpty()) return masks.get(keys.get(0));

        String otherDirect = masks.get(other);
        if (otherDirect != null) return otherDirect;
        String otherPrefix = other + ".";
        keys.clear();
        for (String key : masks.keySet()) {
            if (key.startsWith(otherPrefix)) keys.add(key);
        }
        keys.sort(String::compareTo);
        return keys.isEmpty() ? null : masks.get(keys.get(0));
    }

    public static String maskAsset(CatalogItem item, boolean slim, String side) {
        if (item == null) return null;
        return pickMask(maskMap(item.maskAssets), slim, side);
    }

    public static List<String> maskAssetsForOutfit(List<CatalogItem> outfit, boolean slim) {
        Set<String> assets = new LinkedHashSet<>();
        for (CatalogItem item : outfit) {
            if (item == null || "EMOTE".equalsIgnoreCase(item.slot)) continue;
            String asset = maskAsset(item, slim, item.side);
            if (asset != null) assets.add(asset);
        }
        List<String> out = new ArrayList<>(assets);
        out.sort(String::compareTo);
        return out;
    }

    public static boolean hidesRegularCape(List<CatalogItem> outfit) {
        for (CatalogItem item : outfit) {
            if (item != null && "CAPE".equalsIgnoreCase(item.slot)) return true;
        }
        return false;
    }

    private static boolean covered(byte[] data, int at) {
        return ((data[at + 3] & 0xFF) != 0)
            && ((data[at] & 0xFF) < DARK)
            && ((data[at + 1] & 0xFF) < DARK)
            && ((data[at + 2] & 0xFF) < DARK);
    }

    public static boolean maskHidesAnything(Pixels mask) {
        if (!mask.valid()) return false;
        byte[] data = mask.data;
        for (int at = 0; at < mask.width * mask.height * 4; at += 4) {
            if (covered(data, at)) return true;
        }
        return false;
    }

    public static Set<String> coveredParts(Pixels mask, boolean slim) {
        Set<String> parts = new LinkedHashSet<>();
        if (mask == null || !mask.valid()) return parts;
        for (SkinPart part : SKIN_PARTS) {
            int seen = 0;
            int hidden = 0;
            for (Rect rect : part.rects(slim)) {
                for (int y = rect.y0; y < rect.y1; y++) {
                    int maskY = (int) Math.floor(((double) y * mask.height) / MASK_SIZE);
                    for (int x = rect.x0; x < rect.x1; x++) {
                        int maskX = (int) Math.floor(((double) x * mask.width) / MASK_SIZE);
                        seen++;
                        if (covered(mask.data, (maskY * mask.width + maskX) * 4)) hidden++;
                    }
                }
            }
            if (seen > 0 && hidden >= seen * (part.overlay ? MOSTLY : FULLY)) parts.add(part.name);
        }
        for (SkinPart part : SKIN_PARTS) {
            if (part.layer != null && parts.contains(part.name)) parts.add(part.layer);
        }
        return parts;
    }

    public static boolean cutSkin(Pixels skin, List<Pixels> masks, boolean slim) {
        if (skin == null || !skin.valid()) return false;
        int layoutHeight = skin.width == skin.height * 2 ? skin.height * 2 : skin.height;
        boolean changed = false;
        Set<String> parts = new LinkedHashSet<>();
        for (Pixels mask : masks) {
            if (mask == null || !mask.valid()) continue;
            if (!maskHidesAnything(mask)) continue;
            changed = true;
            for (int y = 0; y < skin.height; y++) {
                int maskY = (int) Math.floor(((double) y * mask.height) / layoutHeight);
                for (int x = 0; x < skin.width; x++) {
                    int maskX = (int) Math.floor(((double) x * mask.width) / skin.width);
                    if (covered(mask.data, (maskY * mask.width + maskX) * 4)) {
                        int at = (y * skin.width + x) * 4;
                        skin.data[at] = 0;
                        skin.data[at + 1] = 0;
                        skin.data[at + 2] = 0;
                        skin.data[at + 3] = 0;
                    }
                }
            }
            parts.addAll(coveredParts(mask, slim));
        }

        for (SkinPart part : SKIN_PARTS) {
            if (part.layer != null && parts.contains(part.name)) parts.add(part.layer);
        }
        for (SkinPart part : SKIN_PARTS) {
            if (!parts.contains(part.name)) continue;
            for (Rect rect : part.rects(slim)) {
                int fromY = (int) Math.floor(((double) rect.y0 * layoutHeight) / MASK_SIZE);
                int toY = Math.min(skin.height, (int) Math.floor(((double) rect.y1 * layoutHeight) / MASK_SIZE));
                int fromX = (int) Math.floor(((double) rect.x0 * skin.width) / MASK_SIZE);
                int toX = (int) Math.floor(((double) rect.x1 * skin.width) / MASK_SIZE);
                for (int y = fromY; y < toY; y++) {
                    int from = (y * skin.width + fromX) * 4;
                    int to = (y * skin.width + toX) * 4;
                    if (from < 0) from = 0;
                    if (to > skin.data.length) to = skin.data.length;
                    if (to > from) Arrays.fill(skin.data, from, to, (byte) 0);
                }
            }
        }
        return changed;
    }

    public static Set<String> coveredParts(List<Pixels> masks, boolean slim) {
        Set<String> parts = new LinkedHashSet<>();
        for (Pixels mask : masks) {
            if (mask == null || !mask.valid()) continue;
            parts.addAll(coveredParts(mask, slim));
        }
        for (SkinPart part : SKIN_PARTS) {
            if (part.layer != null && parts.contains(part.name)) parts.add(part.layer);
        }
        return parts;
    }
}
