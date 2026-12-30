package dev.cheesecosmetic.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Animation {
    public enum Interpolation {LINEAR, CATMULLROM}

    public static final class Component {
        public final double constant;
        public final Molang.Expr expr;

        private Component(double constant, Molang.Expr expr) {
            this.constant = constant;
            this.expr = expr;
        }

        public static Component of(double value) {
            return new Component(value, null);
        }

        public static Component of(Molang.Expr expr) {
            return new Component(0, expr);
        }

        public double eval(Molang.Clock clock) {
            return expr == null ? constant : expr.eval(clock);
        }

        public Component negate() {
            return expr == null ? new Component(-constant, null) : new Component(0, c -> -expr.eval(c));
        }
    }

    public record Vec(Component x, Component y, Component z) {
        public double[] eval(Molang.Clock clock) {
            return new double[]{x.eval(clock), y.eval(clock), z.eval(clock)};
        }
    }

    public record Keyframe(double time, Vec value, Vec before, Interpolation interpolation) {
        public Vec arriving() {
            return before != null ? before : value;
        }
    }

    public static final class BoneClip {
        public final List<Keyframe> rotation;
        public final List<Keyframe> position;
        public final List<Keyframe> scale;

        public BoneClip(List<Keyframe> rotation, List<Keyframe> position, List<Keyframe> scale) {
            this.rotation = rotation;
            this.position = position;
            this.scale = scale;
        }
    }

    public record ParticleRef(double time, String effect, String locator) {
    }

    public static final class Clip {
        public final String name;
        public final double length;
        public final boolean loop;
        public final boolean endless;
        public final Map<String, BoneClip> bones;
        public final List<ParticleRef> particles;

        public Clip(String name, double length, boolean loop, boolean endless, Map<String, BoneClip> bones) {
            this(name, length, loop, endless, bones, List.of());
        }

        public Clip(String name, double length, boolean loop, boolean endless, Map<String, BoneClip> bones,
                    List<ParticleRef> particles) {
            this.name = name;
            this.length = length;
            this.loop = loop;
            this.endless = endless;
            this.bones = bones;
            this.particles = particles == null ? List.of() : List.copyOf(particles);
        }
    }

    public record BonePose(double[] rotation, double[] position, double[] scale) {
    }

    private Animation() {
    }

    private static Component component(JsonElement value, double fallback) {
        if (value == null || value.isJsonNull()) return Component.of(fallback);
        if (value.isJsonPrimitive()) {
            if (value.getAsJsonPrimitive().isNumber()) return Component.of(value.getAsDouble());
            if (value.getAsJsonPrimitive().isString()) {
                Molang.Expr expr = Molang.compile(value.getAsString());
                return expr != null ? Component.of(expr) : Component.of(fallback);
            }
        }
        return Component.of(fallback);
    }

    private static Vec numbers(JsonElement value, double fallback) {
        if (value == null || value.isJsonNull()) return new Vec(Component.of(fallback), Component.of(fallback), Component.of(fallback));
        if (value.isJsonPrimitive()) {
            Component one = component(value, fallback);
            return new Vec(one, one, one);
        }
        if (value.isJsonArray()) {
            JsonArray arr = value.getAsJsonArray();
            return new Vec(
                component(arr.size() > 0 ? arr.get(0) : null, fallback),
                component(arr.size() > 1 ? arr.get(1) : null, fallback),
                component(arr.size() > 2 ? arr.get(2) : null, fallback)
            );
        }
        return new Vec(Component.of(fallback), Component.of(fallback), Component.of(fallback));
    }

    private static Vec resolved(Vec value, Molang.Clock clock) {
        double[] v = value.eval(clock);
        return new Vec(Component.of(v[0]), Component.of(v[1]), Component.of(v[2]));
    }

    private static Vec negateXZ(Vec value) {
        return new Vec(value.x().negate(), value.y(), value.z().negate());
    }

    private static List<Keyframe> turned(List<Keyframe> list) {
        List<Keyframe> out = new ArrayList<>(list.size());
        for (Keyframe frame : list) {
            out.add(new Keyframe(
                frame.time(),
                negateXZ(frame.value()),
                frame.before() != null ? negateXZ(frame.before()) : null,
                frame.interpolation()
            ));
        }
        return out;
    }

    private static List<Keyframe> frames(JsonElement source, double fallback) {
        if (source == null || source.isJsonNull()) return List.of();
        if (source.isJsonPrimitive() || source.isJsonArray()) {
            return List.of(new Keyframe(0, numbers(source, fallback), null, Interpolation.LINEAR));
        }
        if (!source.isJsonObject()) return List.of();
        List<Keyframe> out = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : source.getAsJsonObject().entrySet()) {
            double time;
            try {
                time = Double.parseDouble(entry.getKey());
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (!Double.isFinite(time)) continue;
            JsonElement body = entry.getValue();
            JsonElement value = body;
            JsonElement arriving = null;
            Interpolation interpolation = Interpolation.LINEAR;
            if (body != null && body.isJsonObject()) {
                JsonObject frame = body.getAsJsonObject();
                JsonElement mode = frame.get("lerp_mode");
                if (mode != null && mode.isJsonPrimitive() && mode.getAsJsonPrimitive().isString()) {
                    interpolation = mode.getAsString().equalsIgnoreCase("catmullrom") ? Interpolation.CATMULLROM : Interpolation.LINEAR;
                }
                value = firstPresent(frame, "post", "pre", "vector");
                arriving = frame.get("pre");
            }
            if (value == null || value.isJsonNull()) continue;
            Vec leaving = numbers(value, fallback);
            Vec before = arriving != null && !arriving.isJsonNull() ? numbers(arriving, fallback) : null;
            out.add(new Keyframe(time, leaving, before, interpolation));
        }
        out.sort(Comparator.comparingDouble(Keyframe::time));
        return out;
    }

    private static JsonElement firstPresent(JsonObject obj, String... keys) {
        for (String key : keys) {
            JsonElement e = obj.get(key);
            if (e != null && !e.isJsonNull()) return e;
        }
        return null;
    }

    private static double lastTime(List<Keyframe> list) {
        return list.isEmpty() ? 0 : list.get(list.size() - 1).time();
    }

    public static Map<String, Clip> readAnimations(JsonElement source) {
        Map<String, Clip> clips = new LinkedHashMap<>();
        if (source == null || !source.isJsonObject()) return clips;
        JsonObject root = source.getAsJsonObject();
        JsonElement body = root.has("animations") && !root.get("animations").isJsonNull() ? root.get("animations") : root;
        if (!body.isJsonObject()) return clips;
        for (Map.Entry<String, JsonElement> entry : body.getAsJsonObject().entrySet()) {
            JsonElement raw = entry.getValue();
            if (raw == null || !raw.isJsonObject()) continue;
            JsonObject clip = raw.getAsJsonObject();
            Map<String, BoneClip> bones = new LinkedHashMap<>();
            JsonElement boneRoot = clip.get("bones");
            if (boneRoot != null && boneRoot.isJsonObject()) {
                for (Map.Entry<String, JsonElement> boneEntry : boneRoot.getAsJsonObject().entrySet()) {
                    JsonElement boneRaw = boneEntry.getValue();
                    if (boneRaw == null || !boneRaw.isJsonObject()) continue;
                    JsonObject bone = boneRaw.getAsJsonObject();
                    bones.put(boneEntry.getKey(), new BoneClip(
                        turned(frames(bone.get("rotation"), 0)),
                        frames(bone.get("position"), 0),
                        frames(bone.get("scale"), 1)
                    ));
                }
            }
            List<ParticleRef> particles = readParticleEffects(clip.get("particle_effects"));
            double length = numeric(clip.get("animation_length"));
            if (length <= 0) {
                for (BoneClip bone : bones.values()) {
                    length = Math.max(length, lastTime(bone.rotation));
                    length = Math.max(length, lastTime(bone.position));
                    length = Math.max(length, lastTime(bone.scale));
                }
                for (ParticleRef particle : particles) length = Math.max(length, particle.time());
            }
            if (bones.isEmpty() && particles.isEmpty()) continue;
            if (length <= 0) length = 1;
            JsonElement loopEl = clip.get("loop");
            boolean loop = loopEl == null || loopEl.isJsonNull() || !isFalse(loopEl);
            boolean endless = loopEl != null && loopEl.isJsonPrimitive() && loopEl.getAsJsonPrimitive().isBoolean() && loopEl.getAsBoolean();
            clips.put(entry.getKey(), new Clip(entry.getKey(), length, loop, endless, bones, particles));
        }
        return clips;
    }

    private static boolean isFalse(JsonElement element) {
        if (element.isJsonPrimitive()) {
            if (element.getAsJsonPrimitive().isBoolean()) return !element.getAsBoolean();
            if (element.getAsJsonPrimitive().isString()) return element.getAsString().equalsIgnoreCase("false");
        }
        return false;
    }

    private static double numeric(JsonElement element) {
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) return 0;
        try {
            double v = element.getAsDouble();
            return Double.isFinite(v) ? v : 0;
        } catch (Exception ignored) {
            return 0;
        }
    }

    private static List<ParticleRef> readParticleEffects(JsonElement source) {
        List<ParticleRef> out = new ArrayList<>();
        if (source == null || !source.isJsonObject()) return out;
        for (Map.Entry<String, JsonElement> entry : source.getAsJsonObject().entrySet()) {
            double time;
            try {
                time = Double.parseDouble(entry.getKey());
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (!Double.isFinite(time)) continue;
            addParticleRefs(out, time, entry.getValue());
        }
        out.sort(Comparator.comparingDouble(ParticleRef::time));
        return out;
    }

    private static void addParticleRefs(List<ParticleRef> out, double time, JsonElement value) {
        if (value == null || value.isJsonNull()) return;
        if (value.isJsonArray()) {
            for (JsonElement item : value.getAsJsonArray()) addParticleRefs(out, time, item);
            return;
        }
        if (!value.isJsonObject()) return;
        JsonObject obj = value.getAsJsonObject();
        String effect = null;
        JsonElement effectEl = obj.get("effect");
        if (effectEl != null && effectEl.isJsonPrimitive() && effectEl.getAsJsonPrimitive().isString()) {
            effect = effectEl.getAsString().trim();
        }
        if (effect == null || effect.isEmpty()) return;
        String locator = null;
        JsonElement locatorEl = obj.get("locator");
        if (locatorEl != null && locatorEl.isJsonPrimitive() && locatorEl.getAsJsonPrimitive().isString()) {
            String raw = locatorEl.getAsString().trim();
            if (!raw.isEmpty()) locator = raw;
        }
        out.add(new ParticleRef(time, effect, locator));
    }

    public static Clip pickClip(Map<String, Clip> clips, String name) {
        if (clips.isEmpty()) return null;
        if (name != null && !name.isEmpty() && clips.containsKey(name)) return clips.get(name);
        for (Map.Entry<String, Clip> entry : clips.entrySet()) {
            if (entry.getKey().toLowerCase(java.util.Locale.ROOT).contains("idle")) return entry.getValue();
        }
        return clips.values().iterator().next();
    }

    public static double catmullRom(double p0, double p1, double p2, double p3, double t) {
        double t2 = t * t;
        double t3 = t2 * t;
        return 0.5 * (2 * p1 + (p2 - p0) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2 + (3 * p1 - p0 - 3 * p2 + p3) * t3);
    }

    private static double[] at(List<Keyframe> list, Molang.Clock clock, double fallback) {
        if (list.isEmpty()) return new double[]{fallback, fallback, fallback};
        double time = clock.animTime;
        Keyframe first = list.get(0);
        if (time < first.time()) return first.arriving().eval(clock);
        if (time == first.time() || list.size() == 1) return first.value().eval(clock);
        Keyframe last = list.get(list.size() - 1);
        if (time >= last.time()) return last.value().eval(clock);
        for (int i = 0; i < list.size() - 1; i++) {
            Keyframe from = list.get(i);
            Keyframe to = list.get(i + 1);
            if (time < from.time() || time > to.time()) continue;
            double span = to.time() - from.time();
            double k = span <= 0 ? 0 : (time - from.time()) / span;
            double[] start = from.value().eval(clock);
            double[] target = to.arriving().eval(clock);
            if (from.interpolation() == Interpolation.CATMULLROM) {
                double[] before = i > 0 ? list.get(i - 1).value().eval(clock) : start;
                double[] after = i + 2 < list.size() ? list.get(i + 2).arriving().eval(clock) : target;
                return new double[]{
                    catmullRom(before[0], start[0], target[0], after[0], k),
                    catmullRom(before[1], start[1], target[1], after[1], k),
                    catmullRom(before[2], start[2], target[2], after[2], k)
                };
            }
            return new double[]{
                start[0] + (target[0] - start[0]) * k,
                start[1] + (target[1] - start[1]) * k,
                start[2] + (target[2] - start[2]) * k
            };
        }
        return last.value().eval(clock);
    }

    public static BonePose poseOf(Clip clip, String boneName, double seconds) {
        if (clip == null) return null;
        BoneClip body = clip.bones.get(boneName);
        if (body == null) return null;
        double time = clip.length > 0 ? (clip.loop ? seconds % clip.length : Math.min(seconds, clip.length)) : 0;
        Molang.Clock clock = new Molang.Clock();
        clock.animTime = time;
        clock.lifeTime = seconds;
        double[] rotation = at(body.rotation, clock, 0);
        double[] position = at(body.position, clock, 0);
        double[] scale = at(body.scale, clock, 1);
        return new BonePose(
            new double[]{-rotation[0], rotation[1], -rotation[2]},
            new double[]{position[0], -position[1], position[2]},
            scale
        );
    }
}
