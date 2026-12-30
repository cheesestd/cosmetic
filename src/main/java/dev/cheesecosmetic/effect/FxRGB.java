package dev.cheesecosmetic.effect;

public record FxRGB(float r, float g, float b) {
    public static final FxRGB WHITE = new FxRGB(255f, 255f, 255f);

    public static FxRGB hex(String value) {
        int n = Integer.parseInt(value.startsWith("#") ? value.substring(1) : value, 16);
        return new FxRGB((n >> 16) & 255, (n >> 8) & 255, n & 255);
    }

    public static FxRGB mix(FxRGB a, FxRGB b, float k) {
        return new FxRGB(a.r + (b.r - a.r) * k, a.g + (b.g - a.g) * k, a.b + (b.b - a.b) * k);
    }

    public static FxRGB hot(FxRGB c, float k) {
        return mix(c, WHITE, k);
    }

    public static FxRGB hsv(float h, float s, float v) {
        h = ((h % 1f) + 1f) % 1f;
        float i = (float) Math.floor(h * 6f);
        float f = h * 6f - i;
        float p = v * (1f - s);
        float q = v * (1f - f * s);
        float u = v * (1f - (1f - f) * s);
        float r;
        float g;
        float b;
        switch ((int) i % 6) {
            case 0 -> { r = v; g = u; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = u; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = u; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return new FxRGB(r * 255f, g * 255f, b * 255f);
    }
}
