package dev.cheesecosmetic.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class EffectRenderer {
    private static final int MAX_KILL_SCENES = 8;
    private static final List<KillInstance> KILLS = new ArrayList<>();

    private static final class KillInstance {
        final KillScenes.Scene scene;
        final double x;
        final double y;
        final double z;
        final long startMs;

        KillInstance(KillScenes.Scene scene, double x, double y, double z, long startMs) {
            this.scene = scene;
            this.x = x;
            this.y = y;
            this.z = z;
            this.startMs = startMs;
        }
    }

    private EffectRenderer() {
    }

    public static void spawnKill(String style, double x, double y, double z, long nowMs) {
        KillScenes.Scene scene = KillScenes.build(style);
        synchronized (KILLS) {
            if (KILLS.size() >= MAX_KILL_SCENES) KILLS.remove(0);
            KILLS.add(new KillInstance(scene, x, y, z, nowMs));
        }
    }

    public static void tick(long nowMs) {
        synchronized (KILLS) {
            Iterator<KillInstance> it = KILLS.iterator();
            while (it.hasNext()) {
                KillInstance instance = it.next();
                if (nowMs - instance.startMs > instance.scene.duration() + 400) it.remove();
            }
        }
    }

    public static void reset() {
        synchronized (KILLS) {
            KILLS.clear();
        }
    }

    public static int activeKills() {
        synchronized (KILLS) {
            return KILLS.size();
        }
    }

    public static void render(PoseStack poseStack, Camera camera, float partialTick, long nowMs,
                              String auraStyle) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        List<KillInstance> kills;
        synchronized (KILLS) {
            kills = new ArrayList<>(KILLS);
        }
        boolean hasAura = auraStyle != null && !auraStyle.isEmpty();
        if (kills.isEmpty() && !hasAura) return;

        Quaternionf rotation = camera.rotation();
        Vector3f right = new Vector3f(1, 0, 0).rotate(rotation);
        Vector3f up = new Vector3f(0, 1, 0).rotate(rotation);
        Vector3f forward = new Vector3f(right).cross(up, new Vector3f());
        if (forward.lengthSquared() > 1e-8f) forward.normalize();
        else forward.set(0, 0, 1);
        net.minecraft.world.phys.Vec3 camPos = camera.getPosition();

        MultiBufferSource.BufferSource source = mc.renderBuffers().bufferSource();
        VertexConsumer vc = source.getBuffer(RenderType.DRAGON_RAYS);
        try {
            for (KillInstance inst : kills) {
                double age = nowMs - inst.startMs;
                if (age < 0 || age > inst.scene.duration()) continue;
                double dim = 1.0;
                double fadeStart = inst.scene.duration() - 200.0;
                if (age > fadeStart) dim = Math.max(0.0, (inst.scene.duration() - age) / 200.0);
                poseStack.pushPose();
                try {
                    poseStack.translate((float) (inst.x - camPos.x), (float) (inst.y - camPos.y), (float) (inst.z - camPos.z));
                    Matrix4f matrix = poseStack.last().pose();
                    for (FxParticle p : inst.scene.parts()) {
                        drawParticle(vc, matrix, p, age, dim, right, up, forward);
                    }
                } finally {
                    poseStack.popPose();
                }
            }
            if (hasAura) {
                LocalPlayer player = mc.player;
                if (player != null && player.isAlive() && !player.isSpectator() && !player.isInvisible()) {
                    double px = player.getX();
                    double py = player.getY();
                    double pz = player.getZ();
                    double dx = (player.getX() - player.xo) * partialTick;
                    double dy = (player.getY() - player.yo) * partialTick;
                    double dz = (player.getZ() - player.zo) * partialTick;
                    poseStack.pushPose();
                    try {
                        poseStack.translate((float) (px + dx - camPos.x), (float) (py + dy - camPos.y),
                            (float) (pz + dz - camPos.z));
                        poseStack.mulPose(new Quaternionf().rotationY((float) Math.toRadians(-player.yBodyRot)));
                        Matrix4f matrix = poseStack.last().pose();
                        double t = (nowMs % 3_600_000L) / 1000.0;
                        for (AuraStyles.Dot dot : AuraStyles.collect(auraStyle, t, nowMs)) {
                            drawAuraDot(vc, matrix, dot, right, up);
                        }
                    } finally {
                        poseStack.popPose();
                    }
                }
            }
        } finally {
            source.endBatch(RenderType.DRAGON_RAYS);
        }
    }

    private static void drawParticle(VertexConsumer vc, Matrix4f m, FxParticle p, double ageMs, double dim,
                                     Vector3f right, Vector3f up, Vector3f forward) {
        FxParticle.State st = p.stateAt(ageMs);
        if (st == null) return;
        float alpha = (float) (st.a() * dim);
        if (alpha <= 0.01f) return;
        FxRGB color = st.color();
        double x = st.x();
        double y = st.y();
        double z = st.z();
        double r = st.s();
        double rot = st.ts() * p.spin + p.ang;
        switch (p.kind) {
            case SPRITE -> {
                if (p.glow > 0 && r >= 0.055) {
                    float glowAlpha = (float) (alpha * p.glow * 0.08);
                    double glowRadius = Math.min(r * 1.6, r + 0.333);
                    disc(vc, m, x, y, z, glowRadius, color, glowAlpha, right, up);
                }
                drawSprite(vc, m, p.shape, x, y, z, r, color, alpha, rot, right, up);
            }
            case GROUND -> {
                float thickness = (float) Math.max(0.025, 0.05);
                if (p.glow > 0) {
                    ring(vc, m, x, y, z, r * 1.08, thickness * 1.6f, color,
                        (float) (alpha * p.glow * 0.3), new Vector3f(1, 0, 0), new Vector3f(0, 0, 1));
                }
                ring(vc, m, x, y, z, r, thickness, color, alpha, new Vector3f(1, 0, 0), new Vector3f(0, 0, 1));
            }
            case GROUND_FILL -> discGround(vc, m, x, y, z, r, color, alpha);
            case STREAK -> {
                double damp = p.drag > 0 ? Math.exp(-p.drag * st.ts()) : 1;
                double vx = p.vx * damp;
                double vy = p.vy * damp + p.grav * st.ts();
                double vz = p.vz * damp;
                double sp = Math.sqrt(vx * vx + vy * vy + vz * vz);
                if (sp < 1e-6) sp = 1;
                double len = Math.min(1.2, 0.05 + sp * 0.06);
                double ex = x - (vx / sp) * len;
                double ey = y - (vy / sp) * len;
                double ez = z - (vz / sp) * len;
                double width = Math.max(0.025, r * 2);
                if (p.glow > 0) {
                    line(vc, m, x, y, z, ex, ey, ez, width * 2.2, color, (float) (alpha * p.glow * 0.3),
                        right, forward);
                }
                line(vc, m, x, y, z, ex, ey, ez, width, FxRGB.hot(color, 0.3f), alpha, right, forward);
            }
            case SEGMENT -> {
                double ex = x + p.vx;
                double ey = y + p.vy;
                double ez = z + p.vz;
                double width = Math.max(0.025, r * 2);
                if (p.glow > 0) {
                    line(vc, m, x, y, z, ex, ey, ez, width * 2.2, color, (float) (alpha * p.glow * 0.3),
                        right, forward);
                }
                line(vc, m, x, y, z, ex, ey, ez, width, FxRGB.hot(color, 0.4f), alpha, right, forward);
            }
            case CUBE -> {
                if (p.glow > 0) disc(vc, m, x, y, z, r * 2.2, color, (float) (alpha * p.glow * 0.18), right, up);
                quad(vc, m, x, y, z, r * 1.6, r * 1.6, 0, color, (float) (alpha * 0.45), right, up);
                ring(vc, m, x, y, z, r * 1.05, Math.max(0.02f, (float) r * 0.25f), FxRGB.hot(color, 0.5f),
                    alpha, right, up);
            }
            case TORUS -> {
                double radius = p.s0 * (0.6 + 2 * FxParticle.outCubic(st.k()));
                float thickness = (float) Math.max(0.02, p.s0 * 0.4 * (1 - st.k() * st.k() * st.k()));
                Vector3f normal = new Vector3f((float) p.vx, (float) p.vy, (float) p.vz);
                if (normal.lengthSquared() < 1e-8f) normal.set(0, 1, 0);
                normal.normalize();
                Vector3f u = new Vector3f(-normal.z, 0, normal.x);
                if (Math.abs(normal.y) > 0.9f) u.set(0, normal.z, -normal.y);
                if (u.lengthSquared() < 1e-8f) u.set(1, 0, 0);
                u.normalize();
                Vector3f v = new Vector3f(normal.y * u.z - normal.z * u.y,
                    normal.z * u.x - normal.x * u.z, normal.x * u.y - normal.y * u.x);
                double rr = radius;
                if (p.glow > 0) {
                    float wide = thickness * 2.2f;
                    ringPlane(vc, m, x, y, z, rr, wide, color, (float) (alpha * p.glow * 0.12), u, v);
                }
                ringPlane(vc, m, x, y, z, rr, thickness * 1.4f, color, (float) (alpha * 0.5), u, v);
                ringPlane(vc, m, x, y, z, rr, thickness, FxRGB.hot(color, 0.35f), alpha, u, v);
            }
        }
    }

    private static void drawAuraDot(VertexConsumer vc, Matrix4f m, AuraStyles.Dot dot, Vector3f right, Vector3f up) {
        double x = dot.x();
        double y = dot.y();
        double z = dot.z();
        double s = dot.s();
        double alpha = dot.alpha();
        if (alpha <= 0.01) return;
        double rPx = s * 18.0;
        if (dot.heart() || rPx >= 0.7) {
            float glowAlpha = (float) (alpha * FxLook.AURA.glow * (dot.heart() ? 0.25 : 0.14));
            double glowRadius = dot.heart() ? s * 1.5 : s * 2.2;
            disc(vc, m, x, y, z, glowRadius, dot.color(), glowAlpha, right, up);
        }
        if (dot.heart()) {
            heart(vc, m, x, y, z, s * 1.9, dot.color(), (float) alpha, right, up);
            disc(vc, m, x - s * 0.45, y + s * 0.4, z, s * 0.25, FxRGB.WHITE, (float) (alpha * 0.85), right, up);
        } else {
            disc(vc, m, x, y, z, Math.max(0.006, s * 0.85), FxRGB.hot(dot.color(), 0.2f), (float) alpha, right, up);
        }
    }

    private static void drawSprite(VertexConsumer vc, Matrix4f m, FxParticle.Shape shape, double x, double y, double z,
                                   double r, FxRGB color, float alpha, double rot, Vector3f right, Vector3f up) {
        switch (shape) {
            case GLOW -> {
                disc(vc, m, x, y, z, r * 0.72, color, alpha * 0.1f, right, up);
                disc(vc, m, x, y, z, r * 0.48, color, alpha * 0.22f, right, up);
                disc(vc, m, x, y, z, Math.max(0, r * 0.26), FxRGB.hot(color, 0.5f), alpha * 0.7f, right, up);
            }
            case STAR -> {
                FxRGB c = FxRGB.hot(color, 0.3f);
                quad(vc, m, x, y, z, r, r * 0.18, 0, c, alpha, right, up);
                quad(vc, m, x, y, z, r * 0.18, r, 0, c, alpha, right, up);
                if (r >= 0.17) {
                    quad(vc, m, x, y, z, r * 0.65, r * 0.12, Math.PI / 4, c, alpha * 0.35f, right, up);
                    quad(vc, m, x, y, z, r * 0.12, r * 0.65, Math.PI / 4, c, alpha * 0.35f, right, up);
                }
            }
            case SQUARE -> quad(vc, m, x, y, z, r, r, 0, color, alpha, right, up);
            case PETAL -> {
                double w = r * Math.max(0.05, Math.abs(Math.cos(rot)));
                double h = r * 0.75;
                quad(vc, m, x, y, z, w, h, 0, color, alpha, right, up);
            }
            case HEART -> {
                heart(vc, m, x, y, z, r * 1.8, color, alpha, right, up);
                if (r >= 0.17) {
                    disc(vc, m, x - r * 0.45, y + r * 0.4, z, r * 0.18, FxRGB.WHITE, alpha * 0.8f, right, up);
                }
            }
        }
    }

    private static void tri(VertexConsumer vc, Matrix4f m, double ax, double ay, double az,
                            double bx, double by, double bz, double cx, double cy, double cz,
                            FxRGB color, float alpha) {
        float r = clamp(color.r()) / 255f;
        float g = clamp(color.g()) / 255f;
        float b = clamp(color.b()) / 255f;
        float a = Math.max(0f, Math.min(1f, alpha));
        vc.addVertex(m, (float) ax, (float) ay, (float) az).setColor(r, g, b, a);
        vc.addVertex(m, (float) bx, (float) by, (float) bz).setColor(r, g, b, a);
        vc.addVertex(m, (float) cx, (float) cy, (float) cz).setColor(r, g, b, a);
    }

    private static void triDouble(VertexConsumer vc, Matrix4f m, double ax, double ay, double az,
                                  double bx, double by, double bz, double cx, double cy, double cz,
                                  FxRGB color, float alpha) {
        tri(vc, m, ax, ay, az, bx, by, bz, cx, cy, cz, color, alpha);
        tri(vc, m, ax, ay, az, cx, cy, cz, bx, by, bz, color, alpha);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, double cx, double cy, double cz,
                             double halfW, double halfH, double rot, FxRGB color, float alpha,
                             Vector3f right, Vector3f up) {
        if (halfW <= 0 || halfH <= 0) return;
        float cos = (float) Math.cos(rot);
        float sin = (float) Math.sin(rot);
        Vector3f ax = new Vector3f(right).mul(cos).add(new Vector3f(up).mul(sin)).mul((float) halfW);
        Vector3f ay = new Vector3f(up).mul(cos).add(new Vector3f(right).mul(-sin)).mul((float) halfH);
        double x0 = cx - ax.x - ay.x, y0 = cy - ax.y - ay.y, z0 = cz - ax.z - ay.z;
        double x1 = cx + ax.x - ay.x, y1 = cy + ax.y - ay.y, z1 = cz + ax.z - ay.z;
        double x2 = cx + ax.x + ay.x, y2 = cy + ax.y + ay.y, z2 = cz + ax.z + ay.z;
        double x3 = cx - ax.x + ay.x, y3 = cy - ax.y + ay.y, z3 = cz - ax.z + ay.z;
        triDouble(vc, m, x0, y0, z0, x1, y1, z1, x2, y2, z2, color, alpha);
        triDouble(vc, m, x0, y0, z0, x2, y2, z2, x3, y3, z3, color, alpha);
    }

    private static void disc(VertexConsumer vc, Matrix4f m, double cx, double cy, double cz, double radius,
                             FxRGB color, float alpha, Vector3f right, Vector3f up) {
        if (radius <= 0 || alpha <= 0.01f) return;
        int sides = radius < 0.08 ? 6 : radius < 0.25 ? 10 : 16;
        double prevX = cx + right.x * radius;
        double prevY = cy + right.y * radius;
        double prevZ = cz + right.z * radius;
        for (int i = 1; i <= sides; i++) {
            double a = (i / (double) sides) * Math.PI * 2;
            double ca = Math.cos(a) * radius;
            double sa = Math.sin(a) * radius;
            double nx = cx + right.x * ca + up.x * sa;
            double ny = cy + right.y * ca + up.y * sa;
            double nz = cz + right.z * ca + up.z * sa;
            triDouble(vc, m, cx, cy, cz, prevX, prevY, prevZ, nx, ny, nz, color, alpha);
            prevX = nx;
            prevY = ny;
            prevZ = nz;
        }
    }

    private static void discGround(VertexConsumer vc, Matrix4f m, double cx, double cy, double cz, double radius,
                                   FxRGB color, float alpha) {
        if (radius <= 0 || alpha <= 0.01f) return;
        int sides = 20;
        double prevX = cx + radius;
        double prevZ = cz;
        for (int i = 1; i <= sides; i++) {
            double a = (i / (double) sides) * Math.PI * 2;
            double nx = cx + Math.cos(a) * radius;
            double nz = cz + Math.sin(a) * radius;
            triDouble(vc, m, cx, cy, cz, prevX, cy, prevZ, nx, cy, nz, color, alpha);
            prevX = nx;
            prevZ = nz;
        }
    }

    private static void heart(VertexConsumer vc, Matrix4f m, double cx, double cy, double cz, double radius,
                              FxRGB color, float alpha, Vector3f right, Vector3f up) {
        if (radius <= 0 || alpha <= 0.01f) return;
        int sides = 16;
        double scale = radius / 16.0;
        double centerX = 0;
        double centerY = 0;
        double prevX = 0;
        double prevY = 0;
        for (int i = 0; i <= sides; i++) {
            double t = (i / (double) sides) * Math.PI * 2;
            double sin = Math.sin(t);
            double x = 16 * sin * sin * sin * scale;
            double y = (13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)) * scale;
            if (i == 0) {
                prevX = x;
                prevY = y;
                continue;
            }
            double ax = cx + right.x * prevX + up.x * prevY;
            double ay = cy + right.y * prevX + up.y * prevY;
            double az = cz + right.z * prevX + up.z * prevY;
            double bx = cx + right.x * x + up.x * y;
            double by = cy + right.y * x + up.y * y;
            double bz = cz + right.z * x + up.z * y;
            double centerWorldX = cx + right.x * centerX + up.x * centerY;
            double centerWorldY = cy + right.y * centerX + up.y * centerY;
            double centerWorldZ = cz + right.z * centerX + up.z * centerY;
            triDouble(vc, m, centerWorldX, centerWorldY, centerWorldZ, ax, ay, az, bx, by, bz, color, alpha);
            prevX = x;
            prevY = y;
        }
    }

    private static void line(VertexConsumer vc, Matrix4f m, double ax, double ay, double az,
                             double bx, double by, double bz, double width, FxRGB color, float alpha,
                             Vector3f right, Vector3f forward) {
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-5) return;
        Vector3f side = new Vector3f((float) (dy * forward.z - dz * forward.y),
            (float) (dz * forward.x - dx * forward.z), (float) (dx * forward.y - dy * forward.x));
        if (side.lengthSquared() < 1e-8f) side.set(right);
        side.normalize().mul((float) (width * 0.5));
        double x0 = ax - side.x, y0 = ay - side.y, z0 = az - side.z;
        double x1 = ax + side.x, y1 = ay + side.y, z1 = az + side.z;
        double x2 = bx + side.x, y2 = by + side.y, z2 = bz + side.z;
        double x3 = bx - side.x, y3 = by - side.y, z3 = bz - side.z;
        triDouble(vc, m, x0, y0, z0, x1, y1, z1, x2, y2, z2, color, alpha);
        triDouble(vc, m, x0, y0, z0, x2, y2, z2, x3, y3, z3, color, alpha);
    }

    private static void ring(VertexConsumer vc, Matrix4f m, double cx, double cy, double cz, double radius,
                             float thickness, FxRGB color, float alpha, Vector3f u, Vector3f v) {
        ringPlane(vc, m, cx, cy, cz, radius, thickness, color, alpha, u, v);
    }

    private static void ringPlane(VertexConsumer vc, Matrix4f m, double cx, double cy, double cz, double radius,
                                  float thickness, FxRGB color, float alpha, Vector3f u, Vector3f v) {
        if (radius <= 0 || thickness <= 0 || alpha <= 0.01f) return;
        int sides = 32;
        double inner = Math.max(0, radius - thickness * 0.5);
        double outer = radius + thickness * 0.5;
        for (int i = 0; i < sides; i++) {
            double a0 = (i / (double) sides) * Math.PI * 2;
            double a1 = ((i + 1) / (double) sides) * Math.PI * 2;
            double c0 = Math.cos(a0), s0 = Math.sin(a0);
            double c1 = Math.cos(a1), s1 = Math.sin(a1);
            double ix0 = cx + u.x * (c0 * inner) + v.x * (s0 * inner);
            double iy0 = cy + u.y * (c0 * inner) + v.y * (s0 * inner);
            double iz0 = cz + u.z * (c0 * inner) + v.z * (s0 * inner);
            double ox0 = cx + u.x * (c0 * outer) + v.x * (s0 * outer);
            double oy0 = cy + u.y * (c0 * outer) + v.y * (s0 * outer);
            double oz0 = cz + u.z * (c0 * outer) + v.z * (s0 * outer);
            double ix1 = cx + u.x * (c1 * inner) + v.x * (s1 * inner);
            double iy1 = cy + u.y * (c1 * inner) + v.y * (s1 * inner);
            double iz1 = cz + u.z * (c1 * inner) + v.z * (s1 * inner);
            double ox1 = cx + u.x * (c1 * outer) + v.x * (s1 * outer);
            double oy1 = cy + u.y * (c1 * outer) + v.y * (s1 * outer);
            double oz1 = cz + u.z * (c1 * outer) + v.z * (s1 * outer);
            triDouble(vc, m, ix0, iy0, iz0, ox0, oy0, oz0, ox1, oy1, oz1, color, alpha);
            triDouble(vc, m, ix0, iy0, iz0, ox1, oy1, oz1, ix1, iy1, iz1, color, alpha);
        }
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(255f, v));
    }
}
