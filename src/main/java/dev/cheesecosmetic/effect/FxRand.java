package dev.cheesecosmetic.effect;

public final class FxRand {
    private int state;

    public FxRand(String seed) {
        int h = 0x811c9dc5;
        for (int i = 0; i < seed.length(); i++) {
            h = (h ^ seed.charAt(i)) * 0x01000193;
        }
        this.state = h;
    }

    public FxRand(int seed) {
        this.state = seed;
    }

    public double next() {
        state += 0x6d2b79f5;
        int t = state;
        t = (t ^ (t >>> 15)) * (t | 1);
        t ^= t + (t ^ (t >>> 7)) * (t | 61);
        return ((t ^ (t >>> 14)) & 0xFFFFFFFFL) / 4294967296.0;
    }

    public double between(double a, double b) {
        return a + (b - a) * next();
    }

    public double spread() {
        return next() * 2.0 - 1.0;
    }
}
