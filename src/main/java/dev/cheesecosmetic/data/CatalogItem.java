package dev.cheesecosmetic.data;

import java.util.List;
import java.util.Map;

public final class CatalogItem {
    public static final class Variant {
        public final String name;
        public final String title;
        public final String color;
        public final String textureAsset;
        public final String glowAsset;
        public final String preview;
        public final String rarity;
        public final String code;
        public final Double price;

        public Variant(String name, String title, String color, String textureAsset, String glowAsset,
                       String preview, String rarity, String code, Double price) {
            this.name = name;
            this.title = title;
            this.color = color;
            this.textureAsset = textureAsset;
            this.glowAsset = glowAsset;
            this.preview = preview;
            this.rarity = rarity;
            this.code = code;
            this.price = price;
        }
    }

    public final String id;
    public final String name;
    public final String slot;
    public final String rarity;
    public final String model;
    public final String animation;
    public final String modelAsset;
    public final String textureAsset;
    public final String glowAsset;
    public final String side;
    public final String baseId;
    public final String access;
    public final String channel;

    public final Map<String, String> maskAssets;

    public final Map<String, List<String>> hides;
    public final List<String> tags;
    public final List<Variant> variants;
    public final boolean development;
    public final boolean hidesHelmet;
    public final boolean hidesAllArmor;
    public final java.util.Set<String> hidesArmor;
    public final boolean staffOnly;
    public final String preview;

    public CatalogItem(String id, String name, String slot, String rarity, String model, String animation,
                       String modelAsset, String textureAsset, String glowAsset, String side, String baseId,
                       String access, String channel, Map<String, String> maskAssets, Map<String, List<String>> hides,
                       List<String> tags, List<Variant> variants, boolean development, boolean hidesHelmet,
                       boolean hidesAllArmor, java.util.Set<String> hidesArmor, boolean staffOnly) {
        this(id, name, slot, rarity, model, animation, modelAsset, textureAsset, glowAsset, side, baseId,
            access, channel, maskAssets, hides, tags, variants, development, hidesHelmet, hidesAllArmor, hidesArmor,
            staffOnly, null);
    }

    public CatalogItem(String id, String name, String slot, String rarity, String model, String animation,
                       String modelAsset, String textureAsset, String glowAsset, String side, String baseId,
                       String access, String channel, Map<String, String> maskAssets, Map<String, List<String>> hides,
                       List<String> tags, List<Variant> variants, boolean development, boolean hidesHelmet,
                       boolean hidesAllArmor, java.util.Set<String> hidesArmor, boolean staffOnly, String preview) {
        this.id = id;
        this.name = name;
        this.slot = slot;
        this.rarity = rarity;
        this.model = model;
        this.animation = animation;
        this.modelAsset = modelAsset;
        this.textureAsset = textureAsset;
        this.glowAsset = glowAsset;
        this.side = side;
        this.baseId = baseId;
        this.access = access;
        this.channel = channel;
        this.maskAssets = maskAssets;
        this.hides = hides;
        this.tags = tags;
        this.variants = variants;
        this.development = development;
        this.hidesHelmet = hidesHelmet;
        this.hidesAllArmor = hidesAllArmor;
        this.hidesArmor = hidesArmor;
        this.staffOnly = staffOnly;
        this.preview = preview;
    }

    public String coverId() {
        return baseId != null && !baseId.isEmpty() ? baseId : id;
    }

    public String preview() {
        return preview;
    }

    public Variant variant(String wanted) {
        if (wanted == null || wanted.isEmpty()) return null;
        for (Variant variant : variants) {
            if (variant.name.equalsIgnoreCase(wanted)) return variant;
        }
        return null;
    }

    public Variant defaultVariant() {
        if (variants.isEmpty()) return null;
        String[] preferred = {"white", "default", "normal", "classic", "base", "light"};
        for (String want : preferred) {
            for (Variant variant : variants) {
                if (variant.name.equalsIgnoreCase(want)) return variant;
            }
        }
        return variants.get(0);
    }

    public Variant pickVariant(String wornVariant) {
        Variant chosen = variant(wornVariant);
        return chosen != null ? chosen : defaultVariant();
    }

    public boolean hidesArmorSlot(String slotName) {
        if (hidesAllArmor) return true;
        return hidesArmor.contains(slotName.toUpperCase());
    }
}
