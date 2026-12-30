package dev.cheesecosmetic.effect;

public final class FxLook {
    public enum Mode {SOLID, GRADIENT, CHROMA}

    public final Mode mode;
    public final FxRGB c1;
    public final FxRGB c2;
    public final float glow;

    public FxLook(Mode mode, FxRGB c1, FxRGB c2, float glow) {
        this.mode = mode;
        this.c1 = c1;
        this.c2 = c2;
        this.glow = glow;
    }

    public FxLook withColor(FxRGB color) {
        return new FxLook(Mode.SOLID, color, color, glow);
    }

    public FxRGB pick(float t, long now) {
        if (mode == Mode.SOLID) return c1;
        if (mode == Mode.GRADIENT) return FxRGB.mix(c1, c2, Math.max(0f, Math.min(1f, t)));
        return FxRGB.hsv(((now % 4000L) / 4000f) + t, 0.75f, 1f);
    }

    public static final FxLook KILL = new FxLook(Mode.SOLID, FxRGB.hex("#9fd8ff"), FxRGB.WHITE, 0.6f);
    public static final FxLook AURA = new FxLook(Mode.GRADIENT, FxRGB.hex("#5ec4ff"), FxRGB.hex("#b78cff"), 0.6f);
}
