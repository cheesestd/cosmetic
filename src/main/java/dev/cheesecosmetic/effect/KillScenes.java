package dev.cheesecosmetic.effect;

import java.util.ArrayList;
import java.util.List;

public final class KillScenes {
    private static final double H = 1.8;
    private static final double WID = 0.34 * H;
    private static final double MID = H / 2;
    private static final double GC = 1.25;
    private static final double TAU = Math.PI * 2;
    private static final double RAGDOLL_CRUMBLE = 1000;

    public record Scene(String style, List<FxParticle> parts, int duration) {
    }

    private KillScenes() {
    }

    private static FxRGB pick(FxLook look, double t) {
        return look.pick((float) t, 0L);
    }

    private static FxParticle sprite() {
        return new FxParticle(FxParticle.Kind.SPRITE);
    }

    private static FxParticle flash(FxRGB c, double S, double y, double at) {
        return sprite().born(at).life(320).y(y).size(0.4 * S, S)
            .colors(FxRGB.hot(c, 0.6f), c).fade(0.15);
    }

    private static FxParticle flash(FxRGB c, double S, double y) {
        return flash(c, S, y, 0);
    }

    private static FxParticle shockC(FxLook L, double R, double at) {
        return new FxParticle(FxParticle.Kind.GROUND).born(at).life(550).y(0.04).size(0.15 * R, R)
            .colors(FxRGB.hot(pick(L, 0), 0.3f), pick(L, 1)).fade(0.25).glow(L.glow);
    }

    private static FxParticle shockC(FxLook L, double R) {
        return shockC(L, R, 0);
    }

    private static List<FxParticle> shockS(FxLook L, double R, double at, double y) {
        List<FxParticle> out = new ArrayList<>(2);
        out.add(new FxParticle(FxParticle.Kind.GROUND).born(at).life(480).y(y).size(0.1 * R, 0.7 * R)
            .colors(FxRGB.hot(pick(L, 0), 0.3f), pick(L, 1)).fade(0.25));
        out.add(new FxParticle(FxParticle.Kind.GROUND).born(at).life(480).y(y - 0.002).size(0.12 * R, 0.756 * R)
            .colors(pick(L, 0), pick(L, 1)).alpha(0.5 * L.glow).fade(0.2));
        return out;
    }

    private static List<FxParticle> shockS(FxLook L, double R, double at) {
        return shockS(L, R, at, 0.02);
    }

    private static List<FxParticle> shockS(FxLook L, double R) {
        return shockS(L, R, 0, 0.02);
    }

    private static double[] sphere(FxRand r, double speed) {
        double u = r.spread();
        double a = r.next() * TAU;
        double q = Math.sqrt(1 - u * u);
        return new double[]{Math.cos(a) * q * speed, u * speed, Math.sin(a) * q * speed};
    }

    public static Scene build(String rawStyle) {
        String style = rawStyle == null ? "" : rawStyle.trim();
        if (style.equals("millaPillar")) style = "epochPillar";
        FxLook L = FxLook.KILL;
        FxRand r = new FxRand("kill:" + style);
        List<FxParticle> out = new ArrayList<>();
        int duration;
        switch (style) {
            case "lightning" -> { lightning(out, r, L); duration = 620; }
            case "soul" -> { soul(out, r, L); duration = 1900; }
            case "confetti" -> { confetti(out, r, L); duration = 1900; }
            case "shards" -> { shards(out, r, L); duration = 1300; }
            case "frag" -> { frag(out, r, L); duration = 1150; }
            case "pillar" -> { pillar(out, r, L); duration = 1900; }
            case "ringFlash" -> { ringFlash(out, r, L); duration = 830; }
            case "pixels" -> { pixels(out, r, L); duration = 1500; }
            case "glitch" -> { glitch(out, r, L); duration = 950; }
            case "tombstone" -> { tombstone(out, r, L); duration = 2400; }
            case "snap" -> { snap(out, r, L); duration = 2200; }
            case "angel" -> { angel(out, r, L); duration = 2200; }
            case "blood" -> { blood(out, r); duration = 2200; }
            case "storm" -> { storm(out, r, L); duration = 1500; }
            case "ragdoll" -> { ragdoll(out, r, L); duration = 1900; }
            case "salute" -> { salute(out, r, L); duration = 2000; }
            case "waves" -> { waves(out, r, L); duration = 1100; }
            case "galaxy" -> { galaxy(out, r, L); duration = 1800; }
            case "freeze" -> { freeze(out, r, L); duration = 1500; }
            case "flame" -> { flame(out, r, L); duration = 1700; }
            case "combo" -> { combo(out, r, L); duration = 1700; }
            case "spark" -> { spark(out, r, L); duration = 800; }
            case "epochPillar" -> { epochPillar(out, r, L); duration = 1700; }
            case "rift" -> { rift(out, r, L); duration = 1000; }
            default -> { burst(out, r, L); style = "burst"; duration = 1150; }
        }
        int maxLife = duration;
        for (FxParticle p : out) maxLife = Math.max(maxLife, (int) Math.ceil(p.born + p.life));
        return new Scene(style, List.copyOf(out), Math.max(320, maxLife));
    }

    private static void lightning(List<FxParticle> out, FxRand r, FxLook L) {
        double h = 5.5 + 0.6 * 5;
        int n = 9;
        double[][] pts = new double[n + 1][3];
        pts[0] = new double[]{r.spread() * 0.3, h, r.spread() * 0.3};
        for (int i = 1; i <= n; i++) {
            double t = (double) i / n;
            double j = 0.55 * (1 - 0.6 * t);
            pts[i] = i == n ? new double[]{0, 0, 0} : new double[]{r.spread() * j, h - (h / n) * i, r.spread() * j};
        }
        for (int i = 0; i < n; i++) {
            double[] a = pts[i];
            double[] b = pts[i + 1];
            FxRGB c = pick(L, (double) i / n);
            out.add(new FxParticle(FxParticle.Kind.SEGMENT).life(480).at(a[0], a[1], a[2])
                .vel(b[0] - a[0], b[1] - a[1], b[2] - a[2]).size(0.06 * GC, 0.06 * GC).color(c)
                .glow(Math.max(0.4, L.glow)).fade(0.3).flags(FxParticle.FLICKER));
        }
        for (int at : new int[]{4, 6}) {
            double[] p = pts[at];
            FxRGB c = pick(L, (double) at / n);
            out.add(new FxParticle(FxParticle.Kind.SEGMENT).born(40).life(380).at(p[0], p[1], p[2])
                .vel(r.spread() * 0.8, -0.9 * (h / n), r.spread() * 0.8)
                .size(0.035 * GC, 0.035 * GC).color(c).glow(Math.max(0.4, L.glow)).fade(0.3)
                .flags(FxParticle.FLICKER));
        }
        out.add(flash(pick(L, 1), 1.8 * GC, 0.3));
        out.add(shockC(L, 2.6 * GC));
        for (int i = 0; i < 15; i++) {
            double a = r.next() * TAU;
            double sp = r.between(2.5, 5.5);
            FxRGB c = pick(L, r.next());
            out.add(new FxParticle(FxParticle.Kind.STREAK).life(r.between(420, 620)).y(0.15)
                .vel(Math.cos(a) * sp, r.between(2, 5), Math.sin(a) * sp).drag(3.5).grav(-9)
                .size(0.035, 0.025).colors(FxRGB.hot(c, 0.6f), c).glow(L.glow));
        }
    }

    private static void burst(List<FxParticle> out, FxRand r, FxLook L) {
        out.add(flash(pick(L, 0), 1.4 * GC, MID));
        out.add(shockC(L, 2.2 * GC));
        int n = 16 + 3 * 5;
        for (int i = 0; i < n; i++) {
            double[] v = sphere(r, r.between(3.2, 5.6) * GC);
            FxRGB c = pick(L, (double) i / n);
            out.add(sprite().shape(FxParticle.Shape.STAR).life(r.between(800, 1200)).y(MID)
                .vel(v[0], v[1] + 0.6, v[2]).drag(3.6).grav(-1.2).spin(r.spread() * 3)
                .size(0.2 * GC, 0.06).colors(FxRGB.hot(c, 0.4f), c).glow(L.glow)
                .flags(FxParticle.TWINKLE).ang(r.next() * TAU));
        }
    }

    private static void soul(List<FxParticle> out, FxRand r, FxLook L) {
        out.add(shockC(L, 1.4 * GC));
        int n = 14 + 2 * 5;
        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            FxRGB c = pick(L, t);
            out.add(sprite().born(t * 420).life(r.between(1300, 1700)).y(r.between(0.1, 0.5))
                .vel(0, r.between(1.3, 1.8), 0).drag(0.4)
                .sw(0.35 * GC, 0.35 * GC * 0.6, 5.5).ang(i * 2.4).size(0.12 * GC, 0.03)
                .colors(FxRGB.hot(c, 0.3f), c).fade(0.4).glow(L.glow));
        }
        FxRGB c = pick(L, 0);
        out.add(sprite().life(1600).y(MID).vel(0, 1.1, 0).drag(0.3).size(0.45 * GC, 0.2)
            .colors(FxRGB.hot(c, 0.5f), c).alpha(0.9).glow(L.glow));
    }

    private static void confetti(List<FxParticle> out, FxRand r, FxLook L) {
        out.add(flash(pick(L, 0), 0.9 * GC, MID));
        int n = 30 + 5 * 5;
        for (int i = 0; i < n; i++) {
            double a = r.next() * TAU;
            double sp = r.between(1.2, 3.4) * GC;
            FxRGB c = L.mode == FxLook.Mode.GRADIENT ? FxRGB.mix(L.c1, L.c2, (float) r.next())
                : FxRGB.hsv((float) r.next(), 0.7f, 1f);
            out.add(sprite().shape(FxParticle.Shape.PETAL).life(r.between(1400, 2100)).y(MID)
                .vel(Math.cos(a) * sp, r.between(4.5, 7), Math.sin(a) * sp).drag(2.2).grav(-4.5)
                .spin(r.spread() * 8).ang(r.next() * TAU).size(0.1 * GC, 0.11).color(c)
                .fade(0.7).glow(0.5 * L.glow).flags(FxParticle.WOBBLE));
        }
    }

    private static void shards(List<FxParticle> out, FxRand r, FxLook L) {
        FxRGB c0 = pick(L, 0);
        out.add(flash(c0, 1.6 * GC, MID));
        out.add(shockC(L, 2.4 * GC));
        out.add(new FxParticle(FxParticle.Kind.SEGMENT).life(380).vel(0, H * 1.8, 0)
            .size(0.16 * GC, 0.04).color(c0).glow(Math.max(0.4, L.glow)).flags(FxParticle.FLICKER).fade(0.3));
        int n = 22 + 3 * 5;
        for (int i = 0; i < n; i++) {
            double[] v = sphere(r, r.between(3, 6) * GC);
            FxRGB c = pick(L, (double) i / n);
            out.add(sprite().shape(FxParticle.Shape.SQUARE).life(r.between(900, 1400))
                .y(MID + r.spread() * 0.3 * H).vel(v[0], v[1] + 1.5, v[2]).drag(1.2).grav(-9)
                .spin(r.spread() * 7).size(r.between(0.07, 0.13) * GC, 0.02 * GC)
                .colors(FxRGB.hot(c, 0.5f), c).fade(0.55).glow(L.glow));
        }
        out.add(new FxParticle(FxParticle.Kind.GROUND).born(120).life(600).y(0.03)
            .size(0.3 * GC, 3.2 * GC).colors(FxRGB.hot(pick(L, 1), 0.3f), pick(L, 0))
            .fade(0.25).glow(L.glow));
    }

    private static void frag(List<FxParticle> out, FxRand r, FxLook L) {
        out.add(flash(pick(L, 0), 1.6, 0.48 * H));
        int n = 60 + 16 * 5;
        for (int i = 0; i < n; i++) {
            double r0 = r.between(0.22, 0.52);
            FxRGB c = pick(L, r.next());
            out.add(sprite().life(1150).y(r.between(0.1, H - 0.1)).vel(0, r.spread() * 0.1, 0)
                .sw(r0, r0 + r.between(0.12, 0.4), r.between(0, 0.55)).ang(r.next() * TAU)
                .size(r.between(0.035, 0.055), 0.03).colors(FxRGB.hot(c, (float) (0.5 * r.next())), c)
                .alpha(r.between(0.55, 1)).fade(0.33).glow(0.5 * L.glow));
        }
    }

    private static void pillar(List<FxParticle> out, FxRand r, FxLook L) {
        out.add(shockC(L, 1.8));
        double top = 6 + 0.8 * 5;
        double x = 0;
        double z = 0;
        for (int i = 0; i < 50; i++) {
            double t = (double) i / 49;
            x += r.spread() * 0.03;
            z += r.spread() * 0.03;
            FxRGB c = pick(L, t);
            out.add(sprite().born(t * 180).life(r.between(1400, 1900))
                .at(Math.max(-0.15, Math.min(0.15, x)), top * (1 - t), z)
                .vel(0, r.between(0.15, 0.35), 0).drag(0.8).size(0.16, 0.05)
                .colors(FxRGB.hot(c, 0.6f), c).fade(0.35).glow(Math.max(0.3, L.glow))
                .flags(FxParticle.FLICKER));
        }
    }

    private static void pixels(List<FxParticle> out, FxRand r, FxLook L) {
        out.add(flash(pick(L, 0), 1.1, MID));
        int rows = 13;
        double cell = H / rows;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < 4; col++) {
                for (int layer = 0; layer < 2; layer++) {
                    double up = (double) row / (rows - 1);
                    double x = (col - 1.5) * (WID / 4);
                    FxRGB c = pick(L, up);
                    out.add(sprite().shape(FxParticle.Shape.SQUARE).life(r.between(1100, 1600))
                        .at(x, (row + 0.5) * cell, (layer - 0.5) * 0.16)
                        .vel(Math.signum(x) * 1.6 * r.between(0.25, 0.75) + r.spread() * 0.4,
                            r.between(0, 0.15), r.spread() * 0.5)
                        .drag(1.1).grav(0.8 + 3.4 * up).spin(r.spread() * 3)
                        .size(cell * 0.55, cell * 0.12).colors(FxRGB.hot(c, (float) (0.25 * r.next())), c)
                        .fade(0.45).glow(0.4 * L.glow));
                }
            }
        }
    }

    private static void glitch(List<FxParticle> out, FxRand r, FxLook L) {
        FxRGB red = FxRGB.hex("#ff2a4f");
        FxRGB cyan = FxRGB.hex("#2af4ff");
        double span = 650;
        int slices = 12 + 2 * 5;
        for (int i = 0; i < slices; i++) {
            double born = r.next() * span;
            double life = r.between(140, 320);
            double y = r.next() * H;
            double half = WID * r.between(0.4, 1);
            double th = r.between(0.05, 0.13);
            double x = r.spread() * 0.6 * WID;
            FxRGB c = pick(L, r.next());
            FxRGB[] cols = {red, cyan, c};
            double[] dxs = {-0.045, 0.045, 0};
            double[] alphas = {0.6, 0.6, 1};
            double[] ks = {1, 1, 0.7};
            for (int k = 0; k < 3; k++) {
                out.add(new FxParticle(FxParticle.Kind.SEGMENT).born(born).life(life).at(x - half + dxs[k], y, 0)
                    .vel(half * 2, 0, 0).size(th * ks[k], th * ks[k]).color(cols[k]).alpha(alphas[k])
                    .fade(0.6).flags(FxParticle.FLICKER));
            }
        }
        for (int i = 0; i < slices * 2; i++) {
            FxRGB col = i % 3 == 0 ? red : i % 3 == 1 ? cyan : pick(L, r.next());
            out.add(sprite().shape(FxParticle.Shape.SQUARE).born(r.next() * span).life(r.between(120, 280))
                .at(r.spread() * WID, r.next() * H, 0).size(r.between(0.04, 0.11), 0.05).color(col)
                .fade(0.7).flags(FxParticle.FLICKER));
        }
        FxRGB c = pick(L, 0);
        out.add(flash(c, 1.3, MID, span));
        out.add(new FxParticle(FxParticle.Kind.SEGMENT).born(span).life(260).at(-WID * 2, MID, 0)
            .vel(WID * 4, 0, 0).size(0.06, 0.005).colors(FxRGB.hot(c, 0.6f), c)
            .glow(Math.max(0.4, L.glow)).fade(0.3));
    }

    private static void tombstone(List<FxParticle> out, FxRand r, FxLook L) {
        out.add(flash(pick(L, 0), 1.2, MID));
        out.addAll(shockS(L, 1.6));
        FxRGB stone = pick(L, 0);
        FxRGB edge = pick(L, 1);
        double w = 0.25;
        double sh = 0.55;
        double g = Math.max(0.35, L.glow);
        addSegment(out, 0, -w, 0, -w, sh, stone, g, 0);
        addSegment(out, 0, w, 0, w, sh, stone, g, 0);
        addSegment(out, 0, -w * 1.3, 0, w * 1.3, 0, edge, g, 0);
        for (int s = 0; s < 8; s++) {
            double a0 = Math.PI - (s / 8.0) * Math.PI;
            double a1 = Math.PI - ((s + 1) / 8.0) * Math.PI;
            addSegment(out, 40 + 15 * s, Math.cos(a0) * w, sh + Math.sin(a0) * w,
                Math.cos(a1) * w, sh + Math.sin(a1) * w, FxRGB.mix(stone, edge, s / 8f), g, 0);
        }
        addSegment(out, 200, 0, 0.2, 0, 0.62, edge, g, 0);
        addSegment(out, 240, -0.105, 0.5, 0.105, 0.5, edge, g, 0);
        out.add(sprite().life(2600).y(0.39).size(0.2, 0.8).color(stone).alpha(0.35).fade(0.75)
            .flags(FxParticle.HOLD));
        for (int i = 0; i < 20; i++) {
            FxRGB c = pick(L, r.next());
            out.add(sprite().born(r.next() * 900).life(r.between(1200, 1800)).at(r.spread() * 0.35, r.next() * 0.8, 0)
                .vel(0, r.between(0.35, 0.75), 0).size(0.04, 0.01).colors(FxRGB.hot(c, 0.4f), c)
                .flags(FxParticle.TWINKLE).ang(r.next() * TAU).glow(L.glow));
        }
    }

    private static void addSegment(List<FxParticle> out, double born, double ax, double ay, double bx, double by,
                                   FxRGB color, double glow, double z) {
        out.add(new FxParticle(FxParticle.Kind.SEGMENT).born(born).life(2600 - born).at(ax, ay, z)
            .vel(bx - ax, by - ay, 0).size(0.035, 0.035).color(color).glow(glow).fade(0.75)
            .flags(FxParticle.HOLD));
    }

    private static void snap(List<FxParticle> out, FxRand r, FxLook L) {
        FxRGB dust = FxRGB.hex("#8c7a66");
        int n = 70 + 9 * 5;
        for (int i = 0; i < n; i++) {
            double u = r.next();
            double up = r.next();
            double born = FxParticle.snapOrder(u, up) * 700 + r.next() * 80;
            FxRGB c = pick(L, up);
            boolean sq = i % 2 == 0;
            out.add(sprite().shape(sq ? FxParticle.Shape.SQUARE : FxParticle.Shape.GLOW).born(born)
                .life(r.between(1300, 2000)).at((u - 0.5) * WID, up * H, 0)
                .vel(1.4 * r.between(0.6, 1.6) + r.spread() * 0.2, r.between(0.25, 0.7), r.spread() * 0.2)
                .drag(0.7).grav(0.35).spin(r.spread() * 4).ang(r.next() * TAU)
                .size(sq ? 0.05 : 0.065, 0.012)
                .colors(FxRGB.mix(c, dust, (float) (r.next() * 0.55)), dust)
                .fade(0.35).glow(0.3 * L.glow).flags(FxParticle.WOBBLE));
        }
    }

    private static void angel(List<FxParticle> out, FxRand r, FxLook L) {
        FxRGB core = pick(L, 0);
        FxRGB wing = pick(L, 1);
        double cy = 0.6 * H;
        out.add(sprite().life(2200).y(cy).vel(0, 0.75, 0).size(0.3, 0.18)
            .colors(FxRGB.hot(core, 0.6f), core).glow(L.glow));
        out.add(new FxParticle(FxParticle.Kind.GROUND).born(150).life(2050).y(cy + 0.42).vel(0, 0.75, 0)
            .size(0.05, 0.16).colors(FxRGB.hot(core, 0.5f), core).flags(FxParticle.TWINKLE).fade(0.7));
        for (int side : new int[]{-1, 1}) {
            for (int p = 0; p < 7; p++) {
                double a = ((-15 + (120.0 * p) / 6) * Math.PI) / 180;
                double len = 0.55 - (0.25 * p) / 6;
                for (int j = 0; j < 4; j++) {
                    double d = 0.08 + ((j + 1) / 4.0) * len;
                    double born = 120 + 160 * (j / 3.0) + 35 * p;
                    FxRGB c = FxRGB.mix(core, wing, j / 3f);
                    out.add(sprite().shape(j == 3 ? FxParticle.Shape.PETAL : FxParticle.Shape.GLOW)
                        .born(born).life(2200 - born).at(side * Math.cos(a) * d, cy + Math.sin(a) * d, 0)
                        .vel(0, 0.75, 0).size(0.012, 0.075 - 0.01 * p * 0.6)
                        .colors(FxRGB.hot(c, 0.3f), c).flags(FxParticle.HOLD).fade(0.7).glow(L.glow));
                }
            }
        }
        for (int i = 0; i < 8 + 5; i++) {
            FxRGB c = pick(L, r.next());
            out.add(sprite().shape(FxParticle.Shape.PETAL).born(r.between(300, 1200))
                .life(r.between(1600, 2200)).at(r.spread() * 0.8, r.between(2.2, 2.9), 0)
                .vel(0, -0.35, 0).spin(r.spread() * 3).ang(r.next() * TAU).size(0.05, 0.04)
                .color(c).fade(0.6).flags(FxParticle.WOBBLE));
        }
        out.add(new FxParticle(FxParticle.Kind.SEGMENT).life(900).vel(0, 7, 0).size(0.25, 0.02)
            .color(core).alpha(0.45).fade(0.2).glow(L.glow));
        out.addAll(shockS(L, 1.4));
    }

    private static void ringFlash(List<FxParticle> out, FxRand r, FxLook L) {
        out.add(flash(pick(L, 0), 2, MID));
        addTorus(out, 0, MID, 0.6, 0, 1, 0, 4, pick(L, 0), pick(L, 1), L);
        addTorus(out, 65, MID, 0.45, 0, 0, 1, -3, pick(L, 1), pick(L, 0), L);
        addTorus(out, 130, 0.1, 0.95, 0, 1, 0, 2, pick(L, 1), pick(L, 0), L);
        out.addAll(shockS(L, 2.6, 130));
        for (int i = 0; i < 14 + 2 * 5; i++) {
            double a = r.next() * TAU;
            double sp = r.between(4, 6.5);
            FxRGB c = pick(L, r.next());
            out.add(new FxParticle(FxParticle.Kind.STREAK).life(r.between(380, 540)).y(MID)
                .vel(Math.cos(a) * sp, r.spread() * 0.6, Math.sin(a) * sp).drag(4).size(0.04, 0.02)
                .colors(FxRGB.hot(c, 0.6f), c).glow(L.glow));
        }
    }

    private static void addTorus(List<FxParticle> out, double born, double y, double s, double nx, double ny,
                                 double nz, double spin, FxRGB a, FxRGB b, FxLook L) {
        out.add(new FxParticle(FxParticle.Kind.TORUS).born(born).life(700).y(y).vel(nx, ny, nz)
            .size(s, s).spin(spin).colors(FxRGB.hot(a, 0.4f), b).fade(0.3).glow(L.glow));
    }

    private static void blood(List<FxParticle> out, FxRand r) {
        FxRGB blood = FxRGB.hex("#c0141e");
        FxRGB dark = FxRGB.hex("#5a0610");
        for (int i = 0; i < 24 + 4 * 5; i++) {
            double a = r.next() * TAU;
            double sp = r.between(1.2, 3.6);
            out.add(sprite().life(r.between(900, 1400)).y(0.03)
                .vel(Math.cos(a) * sp, r.between(2.6, 5.4), Math.sin(a) * sp * 0.6).drag(1.4).grav(-11)
                .size(0.08, 0.05).colors(FxRGB.mix(blood, dark, (float) (r.next() * 0.4)), dark)
                .fade(0.7).flags(FxParticle.LAND | FxParticle.SOLID));
        }
        for (int i = 0; i < 12 + 2 * 5; i++) {
            double a = r.next() * TAU;
            double sp = r.between(2.5, 5);
            out.add(new FxParticle(FxParticle.Kind.STREAK).life(r.between(420, 620)).y(0.6 * H)
                .vel(Math.cos(a) * sp, r.between(1.5, 3.5), Math.sin(a) * sp * 0.6).drag(2.5).grav(-9)
                .size(0.05, 0.03).colors(FxRGB.mix(blood, dark, (float) (r.next() * 0.4)), dark)
                .flags(FxParticle.SOLID));
        }
        for (int i = 0; i < 5 + 2; i++) {
            double a = r.next() * TAU;
            double d = r.next() * 0.9;
            out.add(new FxParticle(FxParticle.Kind.GROUND_FILL).born(r.between(250, 500)).life(2600)
                .at(Math.cos(a) * d, 0, Math.sin(a) * d).size(0.02, r.between(0.18, 0.4))
                .colors(FxRGB.mix(blood, dark, (float) (r.next() * 0.4)), dark).alpha(0.9).fade(0.75)
                .flags(FxParticle.SOLID));
        }
    }

    private static void storm(List<FxParticle> out, FxRand r, FxLook L) {
        FxRGB gold = FxRGB.hex("#ffe680");
        FxRGB bolt = FxRGB.hex("#cce6ff");
        FxRGB spark = FxRGB.hex("#ffd980");
        FxRGB warm = FxRGB.hex("#fffae6");
        out.add(flash(FxRGB.mix(pick(L, 0), warm, 0.7f), 1.4, MID));
        out.addAll(shockS(L, 1.2));
        out.addAll(shockS(L, 2.6, 450));
        for (int i = 0; i < 4; i++) {
            double tilt = 0.2 + 0.25 * i;
            FxRGB c = FxRGB.mix(pick(L, i / 4.0), gold, 0.5f);
            addTorus(out, 70 * i, MID + (i - 1.5) * 0.25, 0.18 + 0.08 * i, 0, Math.cos(tilt),
                Math.sin(tilt) * (i % 2 == 1 ? 1 : -1), i % 2 == 1 ? 3 : -3,
                FxRGB.hot(c, 0.4f), c, L);
        }
        for (int i = 0; i < 8; i++) {
            double born = r.next() * 700;
            double life = r.between(160, 280);
            double a = r.next() * TAU;
            double len = r.between(0.35, 0.95);
            FxRGB c = FxRGB.mix(bolt, pick(L, 0), 0.3f);
            double mx = Math.cos(a) * len * 0.5 + r.spread() * 0.12;
            double my = MID + Math.sin(a) * len * 0.5 + r.spread() * 0.12;
            out.add(new FxParticle(FxParticle.Kind.SEGMENT).born(born).life(life).at(0, MID, 0)
                .vel(mx, my - MID, 0).size(0.03, 0.03).color(c).flags(FxParticle.FLICKER).glow(L.glow));
            out.add(new FxParticle(FxParticle.Kind.SEGMENT).born(born).life(life).at(mx, my, 0)
                .vel(Math.cos(a) * len - mx, MID + Math.sin(a) * len - my, 0).size(0.03, 0.03)
                .color(c).flags(FxParticle.FLICKER).glow(L.glow));
        }
        int n = 36 + 4 * 5;
        for (int i = 0; i < n; i++) {
            double u = (double) i / n;
            FxRGB c = i % 4 == 3 ? spark : pick(L, u);
            out.add(sprite().born(r.between(150, 650)).life(1300 - 400 * u).y(r.next() * 0.4 * H)
                .vel(0, r.between(1.4, 3), 0).sw(0.15 + 0.65 * u, Double.NaN, 6.5).ang(r.next() * TAU)
                .size(0.05, 0.015).colors(FxRGB.hot(c, 0.3f), c).fade(0.5).glow(L.glow));
        }
        out.add(new FxParticle(FxParticle.Kind.GROUND_FILL).life(1300).y(0.01).size(0.3, 1.3)
            .colors(pick(L, 0), pick(L, 1)).alpha(0.35).fade(0.4));
    }

    private static void salute(List<FxParticle> out, FxRand r, FxLook L) {
        double top = 1.1 + 0.6 * H;
        double vy = top / 0.48;
        for (int i = 0; i < 6; i++) {
            FxRGB c = pick(L, 0);
            out.add(sprite().shape(FxParticle.Shape.SQUARE).born(i * 55).life(260).y((vy * i * 55) / 1000)
                .size(0.07, 0.02).colors(FxRGB.hot(c, 0.6f), c).glow(L.glow));
        }
        out.add(flash(pick(L, 0), 1.4, top, 480));
        addBall(out, r, L, 480, 0, top, 18 + 2 * 5, 3.6);
        addBall(out, r, L, 640, -0.7, top + 0.3, 8, 1.8);
        addBall(out, r, L, 760, 0.7, top + 0.1, 8, 1.8);
        addBall(out, r, L, 880, 0.2, top - 0.4, 8, 1.8);
    }

    private static void addBall(List<FxParticle> out, FxRand r, FxLook L, double at, double x, double y, int n,
                                double speed) {
        for (int i = 0; i < n; i++) {
            double[] v = sphere(r, speed);
            FxRGB c = pick(L, (double) i / n);
            out.add(sprite().shape(FxParticle.Shape.SQUARE).born(at).life(r.between(900, 1300)).at(x, y, 0)
                .vel(v[0], v[1], v[2]).drag(2.6).grav(-1.6).size(0.075, 0.02)
                .colors(FxRGB.hot(c, 0.5f), c).fade(0.45).flags(FxParticle.TWINKLE)
                .ang(r.next() * TAU).glow(L.glow));
        }
    }

    private static void waves(List<FxParticle> out, FxRand r, FxLook L) {
        out.add(flash(pick(L, 0), 1.6, MID));
        for (int p = 0; p < 4; p++) {
            double at = 150 * p;
            FxRGB c = pick(L, p / 4.0);
            out.addAll(shockS(L.withColor(c), 1.5 + 0.9 * p, at, 0.02 + 0.004 * p));
            for (int i = 0; i < 6; i++) {
                double a = r.next() * TAU;
                double sp = 2.6 + 1.3 * p;
                out.add(sprite().shape(FxParticle.Shape.SQUARE).born(at).life(r.between(520, 720)).y(0.05)
                    .vel(Math.cos(a) * sp, r.between(0.5, 1.1), Math.sin(a) * sp).drag(3).grav(-2.5)
                    .size(0.06, 0.02).colors(FxRGB.hot(c, 0.4f), c).glow(0.6 * L.glow));
            }
        }
    }

    private static void galaxy(List<FxParticle> out, FxRand r, FxLook L) {
        FxRGB c1 = pick(L, 0);
        out.add(sprite().life(1800).y(MID).vel(0, 0.35, 0).size(0.55, 0.1)
            .colors(FxRGB.hot(c1, 0.7f), c1).glow(Math.max(0.5, L.glow)));
        out.addAll(shockS(L, 2));
        int per = 8 + 5;
        for (int arm = 0; arm < 3; arm++) {
            for (int j = 0; j < per; j++) {
                double t = (double) j / (per - 1);
                double born = t * 260;
                FxRGB c = pick(L, t);
                out.add(sprite().shape(FxParticle.Shape.SQUARE).born(born).life(1800 - born).y(MID)
                    .vel(0, r.between(0.55, 1.05) * 0.5, 0).sw(0.15 + 0.9 * t, Double.NaN, 3.4 - 1.6 * t)
                    .ang((arm * TAU) / 3 + t * 3.2).size(0.1 - 0.05 * t, 0.02)
                    .colors(FxRGB.hot(c, 0.4f), c).fade(0.5).glow(L.glow));
            }
        }
        for (int i = 0; i < 10 + 5; i++) {
            FxRGB c = pick(L, r.next());
            out.add(sprite().shape(FxParticle.Shape.STAR).born(r.next() * 700).life(r.between(700, 1200))
                .at(r.spread() * 0.9, MID + r.spread() * 0.8, r.spread() * 0.9).vel(0, 0.3, 0)
                .size(0.11, 0.03).colors(FxRGB.hot(c, 0.5f), c).flags(FxParticle.TWINKLE)
                .ang(r.next() * TAU).glow(L.glow));
        }
    }

    private static void freeze(List<FxParticle> out, FxRand r, FxLook L) {
        FxRGB ice = FxRGB.hex("#b8e6ff");
        out.addAll(shockS(L, 1.8, 650));
        int n = 12 + 5;
        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double a = i * 2.39996;
            double rad = WID * r.between(0.55, 1.05);
            double x = Math.cos(a) * rad;
            double z = Math.sin(a) * rad;
            double y = 0.15 + t * (H - 0.2);
            double half = r.between(0.06, 0.11) * 1.6;
            FxRGB c = FxRGB.mix(pick(L, t), ice, 0.55f);
            out.add(new FxParticle(FxParticle.Kind.CUBE).born(t * 200).life(650 - t * 200).at(x, y, z)
                .size(half, half).colors(FxRGB.hot(c, 0.3f), c).fade(0.95).flags(FxParticle.HOLD).glow(L.glow));
            out.add(new FxParticle(FxParticle.Kind.CUBE).born(650).life(900).at(x, y, z)
                .vel(x * 5, r.between(0.8, 2), z * 5).drag(1.4).grav(-6).size(0.16, 0.06)
                .colors(FxRGB.hot(c, 0.3f), c).fade(0.55).glow(L.glow));
        }
        for (int i = 0; i < 14 + 5; i++) {
            out.add(sprite().shape(FxParticle.Shape.SQUARE).born(r.between(650, 850)).life(800)
                .at(r.spread() * 0.6, r.between(0.3, H), r.spread() * 0.4).vel(0, 0.2, 0).grav(-0.8)
                .size(0.045, 0.01).colors(FxRGB.WHITE, ice).flags(FxParticle.TWINKLE).ang(r.next() * TAU));
        }
    }

    private static void flame(List<FxParticle> out, FxRand r, FxLook L) {
        FxRGB coal = FxRGB.hex("#2b1a12");
        out.add(flash(pick(L, 0), 1.3, MID));
        out.addAll(shockS(L, 1.4));
        int n = 24 + 3 * 5;
        for (int i = 0; i < n; i++) {
            FxRGB c = pick(L, r.next());
            out.add(sprite().shape(FxParticle.Shape.SQUARE).born((i / (double) n) * 600)
                .life(r.between(700, 1200)).at(r.spread() * 0.6 * WID, r.between(0.05, 0.35), r.spread() * 0.6 * WID)
                .vel(0, r.between(1.3, 2.4), 0).drag(0.8).size(r.between(0.13, 0.18), 0.02)
                .colors(FxRGB.hot(c, 0.7f), FxRGB.mix(c, coal, 0.8f)).fade(0.4)
                .glow(Math.max(0.5, L.glow)).flags(FxParticle.FLICKER));
        }
        for (int i = 0; i < 8 + 5; i++) {
            FxRGB c = pick(L, 0);
            out.add(sprite().shape(FxParticle.Shape.SQUARE).born(r.next() * 600).life(1100)
                .at(r.spread() * 0.3, 0.2, 0).vel(r.spread() * 0.3, r.between(1.8, 2.8), 0).drag(0.5)
                .size(0.04, 0.01).colors(FxRGB.hot(c, 0.9f), c));
        }
    }

    private static void combo(List<FxParticle> out, FxRand r, FxLook L) {
        out.add(flash(pick(L, 0), 1.8, MID));
        out.addAll(shockS(L, 2));
        double[][] normals = {{0, 1, 0}, {0.3, 0.2, 1}, {-0.4, 0.4, 1}};
        double[] spins = {3, 1, -1};
        for (int i = 0; i < 3; i++) {
            addTorus(out, 90 * i, MID, 0.3 + 0.13 * i, normals[i][0], normals[i][1], normals[i][2], spins[i],
                FxRGB.hot(pick(L, i / 3.0), 0.4f), pick(L, 1), L);
        }
        for (int i = 0; i < 12 + 2 * 5; i++) {
            double[] v = sphere(r, r.between(2.6, 4.6));
            FxRGB c = pick(L, r.next());
            out.add(sprite().shape(FxParticle.Shape.STAR).life(r.between(800, 1100)).y(MID)
                .vel(v[0], v[1] + 0.5, v[2]).drag(3.2).spin(r.spread() * 6).size(0.17, 0.05)
                .colors(FxRGB.hot(c, 0.4f), c).flags(FxParticle.TWINKLE).ang(r.next() * TAU).glow(L.glow));
        }
        for (int i = 0; i < 5 + 2; i++) {
            FxRGB c = pick(L, r.next());
            out.add(sprite().shape(FxParticle.Shape.HEART).born(r.next() * 250).life(r.between(1200, 1600))
                .at(r.spread() * 0.9, MID, 0).vel(0, r.between(1.1, 1.7), 0).drag(1.1).size(0.16, 0.1)
                .colors(FxRGB.hot(c, 0.3f), c).fade(0.55).flags(FxParticle.WOBBLE).ang(r.next() * TAU).glow(L.glow));
        }
    }

    private static void ragdoll(List<FxParticle> out, FxRand r, FxLook L) {
        for (int i = 0; i < 60; i++) {
            FxRGB c = FxRGB.mix(pick(L, 0), pick(L, 1), (float) r.next());
            out.add(sprite().shape(FxParticle.Shape.SQUARE).born(RAGDOLL_CRUMBLE + r.next() * 200)
                .life(r.between(700, 1100)).at(r.spread() * 1.1, r.between(0.05, 0.35), 0)
                .vel(r.spread() * 0.6, r.between(0.4, 1.2), 0).drag(1.2).grav(-1).size(0.035, 0.008)
                .colors(FxRGB.hot(c, 0.4f), c).glow(L.glow));
        }
    }

    private static void spark(List<FxParticle> out, FxRand r, FxLook L) {
        out.add(flash(pick(L, 0), 1.7, MID));
        out.addAll(shockS(L, 1.4, 0, 0.05));
        int n = 18 + 5;
        for (int i = 0; i < n; i++) {
            double u = r.spread();
            double a = r.next() * TAU;
            double q = Math.sqrt(1 - u * u);
            double sp = r.between(3.2, 6.6);
            FxRGB c = pick(L, (double) i / n);
            out.add(new FxParticle(FxParticle.Kind.STREAK).life(r.between(480, 800)).y(MID)
                .vel(Math.cos(a) * q * sp, Math.abs(u) * sp * 0.8 + 0.6, Math.sin(a) * q * sp)
                .drag(2.6).grav(-4).size(0.07, 0.02).colors(FxRGB.hot(c, 0.85f), c).fade(0.4)
                .glow(Math.max(0.85, L.glow)));
        }
    }

    private static void epochPillar(List<FxParticle> out, FxRand r, FxLook L) {
        int rows = 14;
        double rowMs = 38;
        double step = 0.32;
        out.addAll(shockS(L, 2.2, 0, 0.03));
        for (int row = 0; row < rows; row++) {
            double up = (double) row / rows;
            FxRGB c = pick(L, up);
            double side = 0.5 * (1 - up * 0.6);
            for (int cell = 0; cell < 4; cell++) {
                double a = (TAU * (cell + r.next() * 0.5)) / 4 + row * 0.4;
                out.add(sprite().shape(FxParticle.Shape.SQUARE).born(row * rowMs).life(r.between(520, 680))
                    .at(Math.cos(a) * side * 0.5, 0.1 + row * step, Math.sin(a) * side * 0.5)
                    .vel(0, 0.5 + up * 1.2, 0).size(0.2 * (1 - up * 0.5), 0.04)
                    .colors(FxRGB.hot(c, 0.5f), c).fade(0.3).glow(Math.max(0.5, L.glow)));
            }
        }
        for (int i = 0; i < 12 + 5 * 2; i++) {
            FxRGB c = pick(L, r.next());
            out.add(sprite().shape(FxParticle.Shape.SQUARE).born(r.next() * rows * rowMs)
                .life(r.between(900, 1400)).at(r.spread() * 0.35, 0.1, r.spread() * 0.35)
                .vel(r.spread() * 0.3, r.between(2.4, 4.4), r.spread() * 0.3).drag(0.6).size(0.06, 0.015)
                .colors(FxRGB.hot(c, 0.6f), c).glow(L.glow).flags(FxParticle.TWINKLE));
        }
        out.add(flash(pick(L, 0), 1.2, rows * step, rows * rowMs));
    }

    private static void rift(List<FxParticle> out, FxRand r, FxLook L) {
        int steps = 6;
        out.add(flash(pick(L, 0), 1.5, 0.2));
        out.addAll(shockS(L, 3.2, 0, 0.03));
        for (int crack = 0; crack < 8; crack++) {
            double a = (TAU * crack) / 8;
            for (int s = 0; s < steps; s++) {
                double born = s * 55;
                double d = 0.5 + s * 0.45;
                FxRGB c = pick(L, (double) s / steps);
                double x = Math.cos(a) * d;
                double z = Math.sin(a) * d;
                out.add(sprite().shape(FxParticle.Shape.SQUARE).born(born).life(420).at(x, 0.05, z)
                    .size(0.11, 0.11).colors(FxRGB.hot(c, 0.5f), c).fade(0.3).glow(Math.max(0.5, L.glow)));
                out.add(sprite().shape(FxParticle.Shape.SQUARE).born(born).life(r.between(520, 720))
                    .at(x, 0.1, z).vel(r.spread() * 0.5, r.between(2, 3.8), r.spread() * 0.5).grav(-7)
                    .size(0.07, 0.02).colors(FxRGB.hot(c, 0.4f), c).glow(0.7 * L.glow));
            }
        }
    }
}
