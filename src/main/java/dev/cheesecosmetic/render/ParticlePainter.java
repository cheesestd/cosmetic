package dev.cheesecosmetic.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.cheesecosmetic.client.TextureRepository;
import dev.cheesecosmetic.data.CatalogItem;
import dev.cheesecosmetic.model.Animation;
import dev.cheesecosmetic.model.Molang;
import dev.cheesecosmetic.model.ParticleDefinition;
import dev.cheesecosmetic.model.ParticleRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Client-side simulator/painter for Bedrock particle_effects attached to cosmetic models. */
public final class ParticlePainter {
    private static final int MAX_TOTAL_PARTICLES = 320;
    private static final Map<UUID, Map<String, Sim>> SIMS = new ConcurrentHashMap<>();

    private ParticlePainter() {
    }

    public static void reset() {
        SIMS.clear();
    }

    public static void removePlayer(UUID uuid) {
        if (uuid != null) SIMS.remove(uuid);
    }

    public static void render(AbstractClientPlayer player, CatalogItem item, Animation.Clip clip,
                              TextureRepository.RenderTex tex, PoseStack poseStack, MultiBufferSource buffer,
                              int packedLight, float seconds) {
        if (player == null || item == null || clip == null || clip.particles.isEmpty() || tex == null) return;
        List<EmitterState> emitters = new ArrayList<>();
        for (Animation.ParticleRef ref : clip.particles) {
            ParticleDefinition def = ParticleRepository.get(ref.effect());
            if (def != null) emitters.add(new EmitterState(def));
        }
        if (emitters.isEmpty()) return;

        UUID playerId = player.getUUID();
        String key = item.id + "|" + tex.assetId;
        Map<String, Sim> byPlayer = SIMS.computeIfAbsent(playerId, ignored -> new ConcurrentHashMap<>());
        Sim sim = byPlayer.computeIfAbsent(key, ignored -> new Sim(emitters));

        float dt = 0.05f;
        if (sim.lastSeconds >= 0) {
            float delta = seconds - sim.lastSeconds;
            if (delta > 0 && delta < 0.5f) dt = delta;
            else if (delta >= 0.5f) dt = 0.2f;
            else dt = 0.016f;
        }
        sim.lastSeconds = seconds;
        sim.update(dt);
        if (sim.particles.isEmpty()) return;

        PoseStack.Pose pose = poseStack.last();
        Matrix4f inverse = new Matrix4f(pose.pose()).invert();
        Quaternionf cameraRotation = new Quaternionf(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
        Vector3f cameraRight = new Vector3f(1, 0, 0).rotate(cameraRotation);
        Vector3f cameraUp = new Vector3f(0, 1, 0).rotate(cameraRotation);
        Vector3f worldUp = new Vector3f(0, 1, 0);
        Vector3f horizontalRight = new Vector3f(cameraRight.x, 0, cameraRight.z);
        if (horizontalRight.lengthSquared() < 1e-8f) horizontalRight.set(1, 0, 0);
        horizontalRight.normalize();
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(tex.location));
        int light = 0xF000F0;

        for (Particle particle : sim.particles) {
            if (particle.dead) continue;
            int emitterIndex = particle.emitter;
            if (emitterIndex < 0 || emitterIndex >= sim.emitters.size()) continue;
            EmitterState emitter = sim.emitters.get(emitterIndex);
            particle.prepareClock(emitter);
            Molang.Clock clock = particle.clock;

            double sizeX = particle.def.sizeX.eval(clock);
            double sizeY = particle.def.sizeY.eval(clock);
            if (!(sizeX > 1e-4) || !(sizeY > 1e-4)) continue;
            sizeX = Math.min(sizeX, 4.0);
            sizeY = Math.min(sizeY, 4.0);

            int argb = particle.def.tint.color(clock);
            int alpha = (argb >>> 24) & 0xFF;
            if (alpha <= 0) continue;

            double tw = particle.def.hasUv ? particle.def.uvTexW.eval(clock) : tex.width;
            double th = particle.def.hasUv ? particle.def.uvTexH.eval(clock) : tex.height;
            if (!(tw > 0)) tw = Math.max(1, tex.width);
            if (!(th > 0)) th = Math.max(1, tex.height);
            double ux = particle.def.hasUv ? particle.def.uvX.eval(clock) : 0;
            double uy = particle.def.hasUv ? particle.def.uvY.eval(clock) : 0;
            double uw = particle.def.hasUv ? particle.def.uvW.eval(clock) : tw;
            double uh = particle.def.hasUv ? particle.def.uvH.eval(clock) : th;
            float u0 = (float) (ux / tw);
            float v0 = (float) (uy / th);
            float u1 = (float) ((ux + uw) / tw);
            float v1 = (float) ((uy + uh) / th);

            float cx = (float) particle.x;
            float cy = 1.5f - (float) particle.y;
            float cz = (float) particle.z;

            Vector3f right;
            Vector3f up;
            String facing = particle.def.facing == null ? "rotate_xyz" : particle.def.facing;
            if (facing.equalsIgnoreCase("emitter_transform_xz") || facing.equalsIgnoreCase("lookat_xz")) {
                double angle = Math.toRadians(particle.spin);
                float c = (float) Math.cos(angle);
                float s = (float) Math.sin(angle);
                right = new Vector3f(c, 0, -s).mul((float) (sizeX * 0.5));
                up = new Vector3f(s, 0, c).mul((float) (sizeY * 0.5));
            } else if (facing.equalsIgnoreCase("rotate_y")) {
                double angle = Math.toRadians(particle.spin);
                float c = (float) Math.cos(angle);
                float s = (float) Math.sin(angle);
                Vector3f viewRight = new Vector3f(horizontalRight).mul(c).add(new Vector3f(worldUp).mul(s));
                Vector3f viewUp = new Vector3f(horizontalRight).mul(-s).add(new Vector3f(worldUp).mul(c));
                right = inverse.transformDirection(viewRight).normalize().mul((float) (sizeX * 0.5));
                up = inverse.transformDirection(viewUp).normalize().mul((float) (sizeY * 0.5));
            } else {
                double angle = Math.toRadians(particle.spin);
                float c = (float) Math.cos(angle);
                float s = (float) Math.sin(angle);
                Vector3f viewRight = new Vector3f(cameraRight).mul(c).add(new Vector3f(cameraUp).mul(s));
                Vector3f viewUp = new Vector3f(cameraRight).mul(-s).add(new Vector3f(cameraUp).mul(c));
                right = inverse.transformDirection(viewRight).normalize().mul((float) (sizeX * 0.5));
                up = inverse.transformDirection(viewUp).normalize().mul((float) (sizeY * 0.5));
            }

            float x0 = cx - right.x - up.x;
            float y0 = cy - right.y - up.y;
            float z0 = cz - right.z - up.z;
            float x1 = cx + right.x - up.x;
            float y1 = cy + right.y - up.y;
            float z1 = cz + right.z - up.z;
            float x2 = cx + right.x + up.x;
            float y2 = cy + right.y + up.y;
            float z2 = cz + right.z + up.z;
            float x3 = cx - right.x + up.x;
            float y3 = cy - right.y + up.y;
            float z3 = cz - right.z + up.z;

            Vector3f normal = right.cross(up, new Vector3f());
            if (normal.lengthSquared() > 1e-12f) normal.normalize();
            else normal.set(0, -1, 0);

            int red = (argb >> 16) & 0xFF;
            int green = (argb >> 8) & 0xFF;
            int blue = argb & 0xFF;
            addVertex(consumer, pose, x0, y0, z0, u0, v1, red, green, blue, alpha, light, normal);
            addVertex(consumer, pose, x1, y1, z1, u1, v1, red, green, blue, alpha, light, normal);
            addVertex(consumer, pose, x2, y2, z2, u1, v0, red, green, blue, alpha, light, normal);
            addVertex(consumer, pose, x3, y3, z3, u0, v0, red, green, blue, alpha, light, normal);
        }
    }

    private static void addVertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float z,
                                  float u, float v, int r, int g, int b, int a, int light, Vector3f normal) {
        consumer.addVertex(pose.pose(), x, y, z)
            .setColor(r, g, b, a)
            .setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(pose, normal.x, normal.y, normal.z);
    }

    private static final class EmitterState {
        final ParticleDefinition def;
        final double[] random = new double[4];
        final java.util.Random rng;
        double age;
        double accumulator;
        int alive;

        EmitterState(ParticleDefinition def) {
            this.def = def;
            long seed = ThreadLocalRandom.current().nextLong();
            this.rng = new java.util.Random(seed);
            for (int i = 0; i < random.length; i++) random[i] = rng.nextDouble();
        }
    }

    private static final class Particle {
        final ParticleDefinition def;
        final int emitter;
        final double[] random = new double[4];
        final java.util.Random rng;
        final Map<String, Double> vars = new HashMap<>();
        final Molang.Clock clock = new Molang.Clock();
        double age;
        double lifetime = 1;
        double x;
        double y;
        double z;
        double vx;
        double vy;
        double vz;
        double spin;
        double spinRate;
        boolean dead;

        Particle(ParticleDefinition def, int emitter) {
            this.def = def;
            this.emitter = emitter;
            long seed = ThreadLocalRandom.current().nextLong();
            this.rng = new java.util.Random(seed);
            for (int i = 0; i < random.length; i++) random[i] = rng.nextDouble();
            this.clock.vars = vars;
            this.clock.random = rng::nextDouble;
        }

        void prepareClock(EmitterState emitter) {
            vars.put("variable.particle_age", age);
            vars.put("variable.particle_lifetime", Math.max(1e-4, lifetime));
            vars.put("variable.particle_random_1", random[0]);
            vars.put("variable.particle_random_2", random[1]);
            vars.put("variable.particle_random_3", random[2]);
            vars.put("variable.particle_random_4", random[3]);
            vars.put("variable.emitter_age", emitter.age);
            vars.put("variable.emitter_random_1", emitter.random[0]);
            vars.put("variable.emitter_random_2", emitter.random[1]);
            vars.put("variable.emitter_random_3", emitter.random[2]);
            vars.put("variable.emitter_random_4", emitter.random[3]);
            double over = lifetime > 1e-4 ? age / lifetime : 0;
            vars.put("variable.p_over_age", over);
            vars.put("variable.over_life", over);
            vars.put("variable.p_overlife", over);
            clock.animTime = age;
            clock.lifeTime = emitter.age;
            if (!def.curves.isEmpty()) {
                for (Map.Entry<String, ParticleDefinition.Curve> entry : def.curves.entrySet()) {
                    vars.put(entry.getKey(), entry.getValue().eval(clock));
                }
            }
        }
    }

    private static final class Sim {
        final List<EmitterState> emitters;
        final List<Particle> particles = new ArrayList<>();
        float lastSeconds = -1;

        Sim(List<EmitterState> emitters) {
            this.emitters = emitters;
        }

        void update(float dt) {
            if (dt <= 0) return;
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            for (int i = 0; i < emitters.size(); i++) {
                EmitterState emitter = emitters.get(i);
                emitter.age += dt;
                ParticleDefinition def = emitter.def;
                double rate = evaluateEmitter(def.spawnRate, emitter);
                if (!Double.isFinite(rate)) rate = 0;
                rate = Math.max(0, Math.min(60, rate));
                int maxParticles = (int) Math.round(evaluateEmitter(def.maxParticles, emitter));
                if (maxParticles < 1) maxParticles = 1;
                if (maxParticles > 250) maxParticles = 250;
                emitter.accumulator += rate * dt;
                int guard = 0;
                while (emitter.accumulator >= 1.0 && emitter.alive < maxParticles
                    && particles.size() < MAX_TOTAL_PARTICLES && guard++ < 24) {
                    emitter.accumulator -= 1.0;
                    Particle particle = spawn(def, i, emitter, rnd);
                    if (particle != null) {
                        particles.add(particle);
                        emitter.alive++;
                    }
                }
                if (emitter.accumulator > 2.0) emitter.accumulator = 1.0;
            }
            Iterator<Particle> it = particles.iterator();
            while (it.hasNext()) {
                Particle particle = it.next();
                EmitterState emitter = emitters.get(particle.emitter);
                particle.age += dt;
                if (particle.age >= particle.lifetime) {
                    particle.dead = true;
                    emitter.alive = Math.max(0, emitter.alive - 1);
                    it.remove();
                    continue;
                }
                particle.prepareClock(emitter);
                ParticleDefinition def = particle.def;
                if (def.parametricPosition != null) {
                    particle.x = def.parametricPosition[0].eval(particle.clock);
                    particle.y = def.parametricPosition[1].eval(particle.clock);
                    particle.z = def.parametricPosition[2].eval(particle.clock);
                } else {
                    double ax = def.acceleration[0].eval(particle.clock);
                    double ay = def.acceleration[1].eval(particle.clock);
                    double az = def.acceleration[2].eval(particle.clock);
                    double drag = Math.max(0, def.drag.eval(particle.clock));
                    double factor = drag > 0 ? Math.exp(-drag * dt) : 1.0;
                    particle.vx = particle.vx * factor + ax * dt;
                    particle.vy = particle.vy * factor + ay * dt;
                    particle.vz = particle.vz * factor + az * dt;
                    particle.x += particle.vx * dt;
                    particle.y += particle.vy * dt;
                    particle.z += particle.vz * dt;
                    if (def.collision && particle.y < 0) {
                        particle.y = 0;
                        particle.vy = 0;
                    }
                }
                particle.spin += particle.spinRate * dt;
            }
        }

        private static double evaluateEmitter(ParticleDefinition.Val value, EmitterState emitter) {
            Molang.Clock clock = new Molang.Clock();
            Map<String, Double> vars = new HashMap<>();
            vars.put("variable.emitter_age", emitter.age);
            vars.put("variable.emitter_lifetime", 1.0);
            vars.put("variable.emitter_random_1", emitter.random[0]);
            vars.put("variable.emitter_random_2", emitter.random[1]);
            vars.put("variable.emitter_random_3", emitter.random[2]);
            vars.put("variable.emitter_random_4", emitter.random[3]);
            clock.vars = vars;
            clock.random = emitter.rng::nextDouble;
            clock.lifeTime = emitter.age;
            return value.eval(clock);
        }

        private Particle spawn(ParticleDefinition def, int emitterIndex, EmitterState emitter, ThreadLocalRandom rnd) {
            Particle particle = new Particle(def, emitterIndex);
            particle.age = 0;
            particle.lifetime = 1;
            particle.prepareClock(emitter);
            double life = def.lifetime.eval(particle.clock);
            if (!Double.isFinite(life) || life <= 0) life = 1;
            particle.lifetime = Math.min(life, 30.0);
            particle.prepareClock(emitter);
            Molang.Clock clock = particle.clock;

            double ox = def.offset[0].eval(clock);
            double oy = def.offset[1].eval(clock);
            double oz = def.offset[2].eval(clock);
            double x = ox, y = oy, z = oz;

            switch (def.shape) {
                case DISC -> {
                    double radius = Math.max(0, def.radius.eval(clock));
                    double angle = rnd.nextDouble() * Math.PI * 2.0;
                    double r = def.surfaceOnly ? radius : Math.sqrt(rnd.nextDouble()) * radius;
                    x += Math.cos(angle) * r;
                    z += Math.sin(angle) * r;
                }
                case SPHERE -> {
                    double radius = Math.max(0, def.radius.eval(clock));
                    double[] dir = randomUnit(rnd);
                    double r = def.surfaceOnly ? radius : Math.cbrt(rnd.nextDouble()) * radius;
                    x += dir[0] * r;
                    y += dir[1] * r;
                    z += dir[2] * r;
                }
                case BOX -> {
                    double hx = Math.abs(def.halfDimensions[0].eval(clock));
                    double hy = Math.abs(def.halfDimensions[1].eval(clock));
                    double hz = Math.abs(def.halfDimensions[2].eval(clock));
                    if (def.surfaceOnly) {
                        double u = rnd.nextDouble() * 2 - 1;
                        double v = rnd.nextDouble() * 2 - 1;
                        switch (rnd.nextInt(6)) {
                            case 0 -> { x += hx; y += u * hy; z += v * hz; }
                            case 1 -> { x -= hx; y += u * hy; z += v * hz; }
                            case 2 -> { y += hy; x += u * hx; z += v * hz; }
                            case 3 -> { y -= hy; x += u * hx; z += v * hz; }
                            case 4 -> { z += hz; x += u * hx; y += v * hy; }
                            default -> { z -= hz; x += u * hx; y += v * hy; }
                        }
                    } else {
                        x += (rnd.nextDouble() * 2 - 1) * hx;
                        y += (rnd.nextDouble() * 2 - 1) * hy;
                        z += (rnd.nextDouble() * 2 - 1) * hz;
                    }
                }
                default -> {
                }
            }
            particle.x = x;
            particle.y = y;
            particle.z = z;

            double speed = def.initialSpeed.eval(clock);
            if (!Double.isFinite(speed)) speed = 0;
            double dx;
            double dy;
            double dz;
            if (def.direction != null) {
                dx = def.direction[0].eval(clock);
                dy = def.direction[1].eval(clock);
                dz = def.direction[2].eval(clock);
            } else if (def.shape == ParticleDefinition.Shape.DISC) {
                dx = 0;
                dy = 1;
                dz = 0;
            } else {
                double[] dir = randomUnit(rnd);
                dx = dir[0];
                dy = dir[1];
                dz = dir[2];
            }
            particle.vx = dx * speed;
            particle.vy = dy * speed;
            particle.vz = dz * speed;
            particle.spin = def.initialSpin.eval(clock);
            particle.spinRate = def.spinRate.eval(clock);
            return particle;
        }

        private static double[] randomUnit(ThreadLocalRandom rnd) {
            double z = rnd.nextDouble() * 2 - 1;
            double angle = rnd.nextDouble() * Math.PI * 2;
            double r = Math.sqrt(Math.max(0, 1 - z * z));
            return new double[]{r * Math.cos(angle), z, r * Math.sin(angle)};
        }
    }
}
