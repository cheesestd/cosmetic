package dev.cheesecosmetic.effect;

public final class FxParticle {
    public enum Kind {SPRITE, GROUND, GROUND_FILL, STREAK, SEGMENT, CUBE, TORUS}

    public enum Shape {GLOW, STAR, SQUARE, PETAL, HEART}

    public static final int TWINKLE = 1;
    public static final int FLICKER = 2;
    public static final int POP = 4;
    public static final int WOBBLE = 8;
    public static final int LAND = 16;
    public static final int HOLD = 32;
    public static final int SOLID = 64;

    public final Kind kind;
    public Shape shape = Shape.GLOW;
    public double born;
    public double life = 500;
    public double x;
    public double y;
    public double z;
    public double vx;
    public double vy;
    public double vz;
    public double drag;
    public double grav;
    public double swR;
    public double swR1 = Double.NaN;
    public double swS;
    public double ang;
    public double s0 = 0.1;
    public double s1 = 0.1;
    public FxRGB c0 = FxRGB.WHITE;
    public FxRGB c1 = FxRGB.WHITE;
    public double alpha = 1;
    public double fade = 0.5;
    public double glow;
    public int flags;
    public double spin;

    public FxParticle(Kind kind) {
        this.kind = kind;
    }

    public FxParticle shape(Shape shape) { this.shape = shape; return this; }
    public FxParticle born(double born) { this.born = born; return this; }
    public FxParticle life(double life) { this.life = life; return this; }
    public FxParticle at(double x, double y, double z) { this.x = x; this.y = y; this.z = z; return this; }
    public FxParticle x(double x) { this.x = x; return this; }
    public FxParticle y(double y) { this.y = y; return this; }
    public FxParticle z(double z) { this.z = z; return this; }
    public FxParticle vel(double vx, double vy, double vz) { this.vx = vx; this.vy = vy; this.vz = vz; return this; }
    public FxParticle size(double s0, double s1) { this.s0 = s0; this.s1 = s1; return this; }
    public FxParticle colors(FxRGB c0, FxRGB c1) { this.c0 = c0; this.c1 = c1; return this; }
    public FxParticle color(FxRGB c) { this.c0 = c; this.c1 = c; return this; }
    public FxParticle drag(double drag) { this.drag = drag; return this; }
    public FxParticle grav(double grav) { this.grav = grav; return this; }
    public FxParticle sw(double radius, double radius1, double speed) {
        this.swR = radius;
        this.swR1 = radius1;
        this.swS = speed;
        return this;
    }
    public FxParticle ang(double ang) { this.ang = ang; return this; }
    public FxParticle spin(double spin) { this.spin = spin; return this; }
    public FxParticle alpha(double alpha) { this.alpha = alpha; return this; }
    public FxParticle fade(double fade) { this.fade = fade; return this; }
    public FxParticle glow(double glow) { this.glow = glow; return this; }
    public FxParticle flags(int flags) { this.flags = flags; return this; }

    public State stateAt(double t) {
        double age = t - born;
        if (age < 0 || age >= life) return null;
        double k = age / life;
        double ts = age / 1000.0;
        double d = drag > 0 ? (1.0 - Math.exp(-drag * ts)) / drag : ts;
        double px = x;
        double py = y;
        double pz = z;
        if (kind != Kind.SEGMENT && kind != Kind.TORUS) {
            px += vx * d;
            py += vy * d + 0.5 * grav * ts * ts;
            pz += vz * d;
        }
        if (swR != 0) {
            double radius = Double.isNaN(swR1) ? swR : swR + (swR1 - swR) * k;
            double a = ang + swS * ts;
            px += Math.cos(a) * radius;
            pz += Math.sin(a) * radius;
        }
        if ((flags & LAND) != 0 && py < y) py = y;
        if ((flags & WOBBLE) != 0) {
            px += 0.04 * Math.sin(7 * ts + ang);
            pz += 0.04 * Math.cos(6 * ts + ang);
        }
        double s;
        if ((flags & HOLD) != 0) {
            s = s1 * popHold(k);
        } else {
            s = s0 + (s1 - s0) * outCubic(k);
        }
        if ((flags & POP) != 0 && k > 0.85) s *= 1 + (k - 0.85) * 3;
        double a = alpha * (k < 0.08 ? outQuad(k / 0.08) : 1);
        if (k > fade) {
            double f = (k - fade) / (1 - fade);
            a *= 1 - f * f;
        }
        if ((flags & TWINKLE) != 0) a *= 0.55 + 0.45 * Math.sin(9 * ts + 3 * ang);
        if ((flags & FLICKER) != 0 && (((int) Math.floor(age / 40.0)) & 1) != 0) a *= 0.45;
        return new State(px, py, pz, s, a, FxRGB.mix(c0, c1, (float) k), k, ts);
    }

    public static double snapOrder(double u, double up) {
        return 0.6 * u + 0.4 * (1 - up);
    }

    public static double popHold(double k) {
        if (k < 0.25) {
            double x = k / 0.25;
            double c = 1.70158;
            return 1 + (c + 1) * Math.pow(x - 1, 3) + c * Math.pow(x - 1, 2);
        }
        if (k < 0.75) return 1;
        return 1 - 0.3 * ((k - 0.75) / 0.25);
    }

    public static double outCubic(double k) {
        double inv = 1 - k;
        return 1 - inv * inv * inv;
    }

    public static double outQuad(double k) {
        return 1 - (1 - k) * (1 - k);
    }

    public record State(double x, double y, double z, double s, double a, FxRGB color, double k, double ts) {
    }
}
