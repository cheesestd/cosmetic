package dev.cheesecosmetic.effect;

import java.util.ArrayList;
import java.util.List;

public final class AuraStyles {
    private static final double H = 1.8;
    private static final double PACE = 0.6 + 0.25 * 5;
    private static final double R = 0.55 + 0.04 * 5;
    private static final double MOTE = 0.045 + 0.008 * 5;
    private static final int COUNT = 12;
    private static final double TAU = Math.PI * 2;

    public record Dot(double x, double y, double z, double s, FxRGB color, double alpha, boolean heart) {
    }

    private AuraStyles() {
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }

    private static FxRGB pick(FxLook look, double t, long now) {
        return look.pick((float) t, now);
    }

    private static void spiral(List<Dot> dots, double phase, double t, FxLook L, long now) {
        for (int s = 0; s < 2; s++) {
            for (int i = 0; i < COUNT; i++) {
                for (int j = 0; j < 10; j++) {
                    double u = frac((double) i / COUNT + 0.25 * phase) - j * 0.012;
                    if (u < 0) break;
                    double ang = 2.4 * (phase - j * 0.048) + u * TAU * 1.5 + s * Math.PI;
                    double rad = R * (1 - 0.25 * u);
                    dots.add(new Dot(Math.cos(ang) * rad, u * 1.05 * H, Math.sin(ang) * rad,
                        0.6 * MOTE * (1 - (j / 10.0) * 0.6), pick(L, u, now),
                        Math.sin(Math.PI * u) * (1 - j / 10.0), false));
                }
            }
        }
    }

    private static void rings(List<Dot> dots, double phase, double t, FxLook L, long now) {
        for (int r = 0; r < 3; r++) {
            double u = frac(r / 3.0 + 0.15 * phase);
            double y = u * 1.05 * H;
            double rad = R * (0.85 + 0.3 * Math.sin(Math.PI * u));
            double fade = Math.sin(Math.PI * u);
            double rot = (r % 2 == 1 ? -1 : 1) * 1.2 * t;
            for (int q = 0; q < 36; q++) {
                double ang = rot + (q / 36.0) * TAU;
                dots.add(new Dot(Math.cos(ang) * rad, y, Math.sin(ang) * rad, 0.35 * MOTE,
                    pick(L, 0.5 - 0.5 * Math.cos(ang), now), fade * 0.75, false));
            }
            for (int b = 0; b < COUNT / 2; b++) {
                double ang = rot * 1.5 + (b / (double) (COUNT / 2)) * TAU;
                dots.add(new Dot(Math.cos(ang) * rad, y, Math.sin(ang) * rad, 0.8 * MOTE,
                    pick(L, b / 6.0, now), fade, false));
            }
        }
    }

    private static void orbit(List<Dot> dots, double phase, double t, FxLook L, long now) {
        double cy = 0.55 * H;
        double rad = 1.1 * R;
        for (int o = 0; o < 3; o++) {
            double tilt = (o - 1) * 1.05;
            int dir = o % 2 == 1 ? -1 : 1;
            double head = dir * 2.6 * phase + (o * TAU) / 3;
            int steps = COUNT + 4;
            for (int j = 0; j < steps; j++) {
                double th = head - dir * j * 0.1;
                double lx = Math.cos(th) * rad;
                double lz = Math.sin(th) * rad;
                dots.add(new Dot(lx * Math.cos(tilt), cy + lx * Math.sin(tilt), lz,
                    (j == 0 ? 1.2 : 0.7 * (1 - j / (double) steps)) * MOTE, pick(L, j / (double) steps, now),
                    1 - (j / (double) steps) * 0.7, false));
            }
        }
    }

    private static void hearts(List<Dot> dots, double phase, double t, FxLook L, long now) {
        int n = COUNT / 2;
        for (int i = 0; i < n; i++) {
            double ang = 1.4 * t + (i / (double) n) * TAU;
            double pulse = 1 + 0.12 * Math.max(0, Math.sin(6 * phase + i));
            dots.add(new Dot(Math.cos(ang) * R, 0.6 * H + 0.12 * Math.sin(2 * phase + 1.7 * i),
                Math.sin(ang) * R, 2.6 * MOTE * pulse * 0.5, pick(L, (double) i / n, now), 1, true));
        }
    }

    private static void tornado(List<Dot> dots, double phase, double t, FxLook L, long now) {
        int n = COUNT * 2;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < 5; j++) {
                double p = phase - j * 0.03;
                double u = frac((double) i / n + 0.4 * p);
                double ang = 5 * p + u * TAU * 2.5 + i * 2.39996;
                double rad = 0.15 + 1.4 * R * u;
                dots.add(new Dot(Math.cos(ang) * rad, u * 1.2 * H, Math.sin(ang) * rad,
                    0.8 * MOTE * (1 - j / 6.0), pick(L, u, now), Math.sin(Math.PI * u) * (1 - j / 5.0), false));
            }
        }
    }

    private static void halo(List<Dot> dots, double phase, double t, FxLook L, long now) {
        double cy = H + 0.18 + 0.03 * Math.sin(1.3 * phase);
        double tilt = 0.08 * Math.sin(phase);
        double rad = 0.22 + 0.012 * 5;
        for (int q = 0; q < 28; q++) {
            double ang = (q / 28.0) * TAU;
            double z = Math.sin(ang) * rad;
            dots.add(new Dot(Math.cos(ang) * rad, cy + z * tilt * 3, z, 0.55 * MOTE,
                pick(L, 0.5 - 0.5 * Math.cos(ang + phase), now), 0.85, false));
        }
        for (int b = 0; b < COUNT / 2; b++) {
            double ang = 1.5 * t + (b / (double) (COUNT / 2)) * TAU;
            double z = Math.sin(ang) * rad;
            dots.add(new Dot(Math.cos(ang) * rad, cy + z * tilt * 3, z,
                MOTE * (0.6 + 0.4 * (0.5 + 0.5 * Math.sin(4 * phase + 1.3 * b))),
                pick(L, b / 6.0, now), 1, false));
        }
    }

    private static void hat(List<Dot> dots, double phase, double t, FxLook L, long now, boolean ghost) {
        double breath = ghost ? 0.75 + 0.25 * Math.sin(2.2 * phase) : 1;
        double brimY = H - 0.08 + (ghost ? 0.08 + 0.04 * Math.sin(phase) : 0);
        double rad = 0.42 + 0.03 * 5;
        double tall = 0.32 * (ghost ? 1.1 : 1) + 0.18;
        double rot = (ghost ? 0.5 : 0.8) * t;
        for (int q = 0; q < 16; q++) {
            double a = rot + (q / 16.0) * TAU;
            double bx = Math.cos(a) * rad;
            double bz = Math.sin(a) * rad;
            for (int k = 1; k < 6; k++) {
                double f = k / 6.0;
                FxRGB color = pick(L, f, now);
                if (ghost) color = FxRGB.hot(color, 0.45f);
                dots.add(new Dot(bx * (1 - f), brimY + tall * f, bz * (1 - f), 0.25 * MOTE,
                    color, (0.75 - 0.4 * f) * breath, false));
            }
        }
        for (int q = 0; q < 32; q++) {
            double a = (q / 32.0) * TAU;
            FxRGB color = pick(L, 0.5 - 0.5 * Math.cos(a + rot), now);
            if (ghost) color = FxRGB.hot(color, 0.45f);
            dots.add(new Dot(Math.cos(a) * rad, brimY, Math.sin(a) * rad, 0.45 * MOTE,
                color, breath, false));
        }
        FxRGB top = pick(L, 1, now);
        if (ghost) top = FxRGB.hot(top, 0.45f);
        dots.add(new Dot(0, brimY + tall, 0.01, 1.1 * MOTE, top, 1, false));
        if (ghost) {
            for (int f = 0; f < 6; f++) {
                double u = frac(f / 6.0 + 0.3 * phase);
                double a = (f / 6.0) * TAU + 0.5 * t;
                dots.add(new Dot(Math.cos(a) * rad * 0.9, brimY + u * 0.5, Math.sin(a) * rad * 0.9,
                    0.7 * MOTE, FxRGB.hot(pick(L, u, now), 0.3f), 0.7 * Math.sin(Math.PI * u), false));
            }
        }
    }

    private static void star(List<Dot> dots, double phase, double t, FxLook L, long now) {
        double cy = H + 0.75 + 0.04 * Math.sin(phase);
        double outer = 0.28 * 1.05;
        double inner = outer * 0.42;
        double rot = 1.1 * t;
        double[][] pts = new double[10][3];
        for (int k = 0; k < 10; k++) {
            double f = -Math.PI / 2 + (k * Math.PI) / 5;
            double r = k % 2 == 1 ? inner : outer;
            double lx = Math.cos(f) * r;
            pts[k][0] = lx * Math.cos(rot);
            pts[k][1] = cy - Math.sin(f) * r;
            pts[k][2] = lx * Math.sin(rot);
        }
        for (int k = 0; k < 10; k++) {
            double[] a = pts[k];
            double[] b = pts[(k + 1) % 10];
            for (int s = 0; s < 4; s++) {
                double f = s / 4.0;
                dots.add(new Dot(a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, 0.02,
                    0.4 * MOTE, pick(L, 0.5 + 0.5 * Math.sin(k + phase), now), 1, false));
            }
            if (k % 2 == 0) {
                dots.add(new Dot(a[0], a[1], 0.02,
                    MOTE * (0.7 + 0.4 * Math.max(0, Math.sin(5 * phase + 1.3 * k))),
                    pick(L, k / 10.0, now), 1, false));
            }
        }
        dots.add(new Dot(0, cy, 0.03, 1.4 * MOTE, pick(L, 0, now), 1, false));
    }

    private static void tentacles(List<Dot> dots, double phase, double t, FxLook L, long now) {
        int n = Math.max(2, Math.round(COUNT / 3f));
        for (int arm = 0; arm < n; arm++) {
            int side = arm % 2 == 1 ? 1 : -1;
            double yaw = (side * (48 + 26 * Math.floor(arm / 2.0)) * Math.PI) / 180;
            double dx = Math.sin(yaw);
            double dz = -Math.cos(yaw);
            double baseY = (arm % 2 == (int) Math.floor(arm / 2.0) % 2 ? 0.55 : 0.68) * H;
            for (int s = 0; s < 18; s++) {
                double f = s / 17.0;
                double along = f * 1.5;
                double curl = Math.sin(f * Math.PI * 1.3 + 1.6 * phase + 1.3 * arm) * 0.28 * f;
                dots.add(new Dot(dx * along * 0.9 + curl * -dz, baseY + 0.35 * along - 0.25 * f * f + curl * 0.6,
                    -0.15 + dz * along * 0.6, 0.12 - 0.095 * f, pick(L, f, now), 1 - 0.35 * f, false));
            }
        }
    }

    private static void wings(List<Dot> dots, double phase, double t, FxLook L, long now) {
        double baseY = 0.76 * H;
        double flap = 0.28 * Math.sin(2.2 * phase);
        for (int side : new int[]{-1, 1}) {
            for (int f = 0; f < 5; f++) {
                double share = f / 4.0;
                double len = 1.3 - 0.45 * share;
                double ang = 1.15 - share + flap;
                for (int j = 0; j < 10; j++) {
                    double tt = j / 9.0;
                    double d = 0.12 + tt * len;
                    dots.add(new Dot(side * Math.cos(ang) * d, baseY + Math.sin(ang) * d,
                        -0.2 - (0.35 + 0.25 * share) * tt, (0.05 + 0.02 * (1 - share)) * (1 - 0.7 * tt),
                        pick(L, share * 0.5 + tt * 0.5, now), 0.85, false));
                }
            }
        }
    }

    public static List<Dot> collect(String rawStyle, double t, long now) {
        String style = rawStyle == null ? "" : rawStyle.trim();
        List<Dot> dots = new ArrayList<>();
        double phase = t * PACE;
        FxLook L = FxLook.AURA;
        switch (style) {
            case "rings" -> rings(dots, phase, t, L, now);
            case "orbit" -> orbit(dots, phase, t, L, now);
            case "hearts" -> hearts(dots, phase, t, L, now);
            case "star" -> star(dots, phase, t, L, now);
            case "tornado" -> tornado(dots, phase, t, L, now);
            case "halo" -> halo(dots, phase, t, L, now);
            case "hat" -> hat(dots, phase, t, L, now, false);
            case "ghostHat" -> hat(dots, phase, t, L, now, true);
            case "tentacles" -> tentacles(dots, phase, t, L, now);
            case "wings" -> wings(dots, phase, t, L, now);
            default -> spiral(dots, phase, t, L, now);
        }
        return dots;
    }
}
