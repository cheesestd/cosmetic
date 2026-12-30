package dev.cheesecosmetic.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Parsed subset of a Bedrock particle_effect description used by cosmetic auras. */
public final class ParticleDefinition {
    public enum Shape {POINT, DISC, SPHERE, BOX}

    public static final class Val {
        public final Molang.Expr expr;
        public final double value;

        private Val(Molang.Expr expr, double value) {
            this.expr = expr;
            this.value = value;
        }

        public static Val constant(double value) {
            return new Val(null, value);
        }

        public double eval(Molang.Clock clock) {
            if (expr != null) {
                double result = expr.eval(clock);
                return Double.isFinite(result) ? result : 0.0;
            }
            return value;
        }
    }

    public record Curve(Val input, Val range, double[] nodes) {
        public double eval(Molang.Clock clock) {
            if (nodes.length == 0) return 0;
            double raw = input.eval(clock);
            double span = range.eval(clock);
            double t = span != 0 ? raw / span : 0;
            if (!Double.isFinite(t)) t = 0;
            t = Math.max(0, Math.min(1, t));
            if (nodes.length == 1) return nodes[0];
            double at = t * (nodes.length - 1);
            int i = (int) Math.floor(at);
            if (i >= nodes.length - 1) return nodes[nodes.length - 1];
            double k = at - i;
            return nodes[i] + (nodes[i + 1] - nodes[i]) * k;
        }
    }

    public static final class Tint {
        private static final int WHITE = 0xFFFFFFFF;
        public final int solid;
        public final double[] stops;
        public final int[] colors;
        public final Val interpolant;

        private Tint(int solid) {
            this.solid = solid;
            this.stops = null;
            this.colors = null;
            this.interpolant = null;
        }

        private Tint(double[] stops, int[] colors, Val interpolant) {
            this.solid = WHITE;
            this.stops = stops;
            this.colors = colors;
            this.interpolant = interpolant;
        }

        public static Tint white() {
            return new Tint(WHITE);
        }

        public int color(Molang.Clock clock) {
            if (colors == null || colors.length == 0) return solid;
            if (colors.length == 1) return colors[0];
            double t = interpolant.eval(clock);
            if (!Double.isFinite(t)) t = 0;
            t = Math.max(0, Math.min(1, t));
            int last = colors.length - 1;
            if (t <= stops[0]) return colors[0];
            if (t >= stops[last]) return colors[last];
            for (int i = 0; i < last; i++) {
                if (t <= stops[i + 1]) {
                    double span = stops[i + 1] - stops[i];
                    double k = span <= 1e-9 ? 0 : (t - stops[i]) / span;
                    return lerpColor(colors[i], colors[i + 1], k);
                }
            }
            return colors[last];
        }
    }

    public final String id;
    public final Map<String, Curve> curves;

    public final Shape shape;
    public final Val[] offset;
    public final Val radius;
    public final Val[] halfDimensions;
    public final boolean surfaceOnly;
    public final Val[] direction;

    public final Val spawnRate;
    public final Val maxParticles;
    public final Val lifetime;
    public final Val initialSpeed;
    public final Val initialSpin;
    public final Val spinRate;
    public final Val[] acceleration;
    public final Val drag;
    public final Val[] parametricPosition;

    public final Val sizeX;
    public final Val sizeY;
    public final String facing;
    public final boolean hasUv;
    public final Val uvTexW;
    public final Val uvTexH;
    public final Val uvX;
    public final Val uvY;
    public final Val uvW;
    public final Val uvH;
    public final Tint tint;
    public final boolean collision;

    private ParticleDefinition(String id, Map<String, Curve> curves, Shape shape, Val[] offset, Val radius,
                               Val[] halfDimensions, boolean surfaceOnly, Val[] direction, Val spawnRate,
                               Val maxParticles, Val lifetime, Val initialSpeed, Val initialSpin, Val spinRate,
                               Val[] acceleration, Val drag, Val[] parametricPosition, Val sizeX, Val sizeY,
                               String facing, boolean hasUv, Val uvTexW, Val uvTexH, Val uvX, Val uvY,
                               Val uvW, Val uvH, Tint tint, boolean collision) {
        this.id = id;
        this.curves = curves;
        this.shape = shape;
        this.offset = offset;
        this.radius = radius;
        this.halfDimensions = halfDimensions;
        this.surfaceOnly = surfaceOnly;
        this.direction = direction;
        this.spawnRate = spawnRate;
        this.maxParticles = maxParticles;
        this.lifetime = lifetime;
        this.initialSpeed = initialSpeed;
        this.initialSpin = initialSpin;
        this.spinRate = spinRate;
        this.acceleration = acceleration;
        this.drag = drag;
        this.parametricPosition = parametricPosition;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.facing = facing;
        this.hasUv = hasUv;
        this.uvTexW = uvTexW;
        this.uvTexH = uvTexH;
        this.uvX = uvX;
        this.uvY = uvY;
        this.uvW = uvW;
        this.uvH = uvH;
        this.tint = tint;
        this.collision = collision;
    }

    public static Val val(JsonElement element, double fallback) {
        if (element == null || element.isJsonNull()) return Val.constant(fallback);
        if (element.isJsonPrimitive()) {
            JsonPrimitive p = element.getAsJsonPrimitive();
            if (p.isNumber()) {
                double v = p.getAsDouble();
                return Val.constant(Double.isFinite(v) ? v : fallback);
            }
            if (p.isBoolean()) return Val.constant(p.getAsBoolean() ? 1 : 0);
            if (p.isString()) {
                String raw = p.getAsString().trim();
                if (raw.isEmpty()) return Val.constant(fallback);
                Molang.Expr expr = Molang.compile(raw);
                if (expr != null) return new Val(expr, 0);
                return Val.constant(fallback);
            }
        }
        return Val.constant(fallback);
    }

    private static Val[] vec(JsonElement element, double fallback) {
        if (element != null && element.isJsonArray()) {
            JsonArray arr = element.getAsJsonArray();
            Val[] out = new Val[3];
            for (int i = 0; i < 3; i++) out[i] = val(i < arr.size() ? arr.get(i) : null, fallback);
            return out;
        }
        if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            String axis = element.getAsString().trim().toLowerCase(Locale.ROOT);
            if (axis.equals("x")) return new Val[]{Val.constant(1), Val.constant(0), Val.constant(0)};
            if (axis.equals("y")) return new Val[]{Val.constant(0), Val.constant(1), Val.constant(0)};
            if (axis.equals("z")) return new Val[]{Val.constant(0), Val.constant(0), Val.constant(1)};
        }
        Val one = val(element, fallback);
        return new Val[]{one, one, one};
    }

    private static Val[] offsetVec(JsonElement element, double fallback) {
        if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            String axis = element.getAsString().trim().toLowerCase(Locale.ROOT);
            if (axis.equals("x") || axis.equals("y") || axis.equals("z")) {
                double[] base = new double[3];
                base[axis.equals("x") ? 0 : axis.equals("y") ? 1 : 2] = fallback;
                return new Val[]{Val.constant(base[0]), Val.constant(base[1]), Val.constant(base[2])};
            }
        }
        return vec(element, fallback);
    }

    private static JsonObject obj(JsonElement element) {
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    private static JsonObject component(JsonObject components, String name) {
        if (components == null) return null;
        JsonElement e = components.get(name);
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
    }

    private static boolean flag(JsonObject obj, String name, boolean fallback) {
        if (obj == null) return fallback;
        JsonElement e = obj.get(name);
        if (e == null || e.isJsonNull() || !e.isJsonPrimitive()) return fallback;
        JsonPrimitive p = e.getAsJsonPrimitive();
        if (p.isBoolean()) return p.getAsBoolean();
        if (p.isNumber()) return p.getAsDouble() != 0;
        if (p.isString()) return p.getAsString().equalsIgnoreCase("true");
        return fallback;
    }

    private static String text(JsonObject obj, String name, String fallback) {
        if (obj == null) return fallback;
        JsonElement e = obj.get(name);
        if (e == null || e.isJsonNull() || !e.isJsonPrimitive()) return fallback;
        String s = e.getAsString().trim();
        return s.isEmpty() ? fallback : s;
    }

    private static double number(JsonElement element, double fallback) {
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) return fallback;
        try {
            double v = element.getAsDouble();
            return Double.isFinite(v) ? v : fallback;
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static Map<String, Curve> readCurves(JsonElement element) {
        Map<String, Curve> out = new LinkedHashMap<>();
        JsonObject root = obj(element);
        if (root == null) return out;
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            String raw = entry.getKey();
            if (raw == null || raw.trim().isEmpty()) continue;
            String key = raw.trim().toLowerCase(Locale.ROOT);
            if (!key.startsWith("variable.")) key = "variable." + key;
            JsonObject curve = obj(entry.getValue());
            if (curve == null) continue;
            JsonElement nodesEl = curve.get("nodes");
            if (nodesEl == null || !nodesEl.isJsonArray()) continue;
            JsonArray arr = nodesEl.getAsJsonArray();
            double[] nodes = new double[arr.size()];
            boolean valid = arr.size() > 0;
            for (int i = 0; i < arr.size(); i++) {
                nodes[i] = number(arr.get(i), Double.NaN);
                if (!Double.isFinite(nodes[i])) nodes[i] = 0;
            }
            if (!valid) continue;
            Val input = val(curve.get("input"), 0);
            Val range = val(curve.get("horizontal_range"), 1);
            out.put(key, new Curve(input, range, nodes));
        }
        return out;
    }

    private static int parseHexColor(String raw) {
        if (raw == null) return 0xFFFFFFFF;
        String s = raw.trim();
        if (s.startsWith("#")) s = s.substring(1);
        try {
            if (s.length() == 8) return (int) Long.parseLong(s, 16);
            if (s.length() == 6) return 0xFF000000 | (int) Long.parseLong(s, 16);
        } catch (NumberFormatException ignored) {
        }
        return 0xFFFFFFFF;
    }

    private static int colorFromPrimitive(JsonElement element, int fallback) {
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) return fallback;
        JsonPrimitive p = element.getAsJsonPrimitive();
        if (p.isString()) return parseHexColor(p.getAsString());
        if (p.isNumber()) return 0xFF000000 | (int) Math.round(p.getAsDouble()) & 0xFFFFFF;
        return fallback;
    }

    private static int colorFromArray(JsonElement element) {
        if (element == null || !element.isJsonArray()) return 0xFFFFFFFF;
        JsonArray a = element.getAsJsonArray();
        double r = a.size() > 0 ? number(a.get(0), 1) : 1;
        double g = a.size() > 1 ? number(a.get(1), 1) : 1;
        double b = a.size() > 2 ? number(a.get(2), 1) : 1;
        double al = a.size() > 3 ? number(a.get(3), 1) : 1;
        r = Math.max(0, Math.min(1, r));
        g = Math.max(0, Math.min(1, g));
        b = Math.max(0, Math.min(1, b));
        al = Math.max(0, Math.min(1, al));
        return ((int) Math.round(al * 255) << 24) | ((int) Math.round(r * 255) << 16)
            | ((int) Math.round(g * 255) << 8) | (int) Math.round(b * 255);
    }

    private static Tint readTint(JsonObject components) {
        JsonObject tint = component(components, "minecraft:particle_appearance_tinting");
        if (tint == null) return Tint.white();
        JsonElement colorEl = tint.get("color");
        if (colorEl == null || colorEl.isJsonNull()) return Tint.white();
        if (colorEl.isJsonPrimitive()) {
            return new Tint(colorFromPrimitive(colorEl, 0xFFFFFFFF));
        }
        if (colorEl.isJsonArray()) {
            return new Tint(colorFromArray(colorEl));
        }
        JsonObject color = obj(colorEl);
        if (color == null) return Tint.white();
        JsonElement gradientEl = color.get("gradient");
        if (gradientEl == null || gradientEl.isJsonNull()) {
            JsonElement c = color.get("color");
            if (c != null && c.isJsonArray()) return new Tint(colorFromArray(c));
            return new Tint(colorFromPrimitive(c, 0xFFFFFFFF));
        }
        List<Double> stops = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        if (gradientEl.isJsonArray()) {
            JsonArray arr = gradientEl.getAsJsonArray();
            for (int i = 0; i < arr.size(); i++) {
                JsonElement c = arr.get(i);
                double stop = arr.size() <= 1 ? 0 : i / (double) (arr.size() - 1);
                stops.add(stop);
                colors.add(c != null && c.isJsonArray() ? colorFromArray(c) : colorFromPrimitive(c, 0xFFFFFFFF));
            }
        } else {
            JsonObject gradient = obj(gradientEl);
            if (gradient != null) {
                List<Map.Entry<Double, Integer>> items = new ArrayList<>();
                for (Map.Entry<String, JsonElement> entry : gradient.entrySet()) {
                    try {
                        double stop = Double.parseDouble(entry.getKey());
                        if (!Double.isFinite(stop)) continue;
                        stop = Math.max(0, Math.min(1, stop));
                        int c = entry.getValue() != null && entry.getValue().isJsonArray()
                            ? colorFromArray(entry.getValue())
                            : colorFromPrimitive(entry.getValue(), 0xFFFFFFFF);
                        items.add(new java.util.AbstractMap.SimpleEntry<>(stop, c));
                    } catch (NumberFormatException ignored) {
                    }
                }
                items.sort(Map.Entry.comparingByKey());
                for (Map.Entry<Double, Integer> item : items) {
                    stops.add(item.getKey());
                    colors.add(item.getValue());
                }
            }
        }
        if (stops.isEmpty()) return Tint.white();
        double[] stopArr = new double[stops.size()];
        int[] colorArr = new int[colors.size()];
        for (int i = 0; i < stops.size(); i++) {
            stopArr[i] = stops.get(i);
            colorArr[i] = colors.get(i);
        }
        Val interpolant = val(color.get("interpolant"), 0);
        return new Tint(stopArr, colorArr, interpolant);
    }

    private static int lerpColor(int a, int b, double k) {
        k = Math.max(0, Math.min(1, k));
        int aa = (a >>> 24) & 0xFF, ar = (a >>> 16) & 0xFF, ag = (a >>> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >>> 16) & 0xFF, bg = (b >>> 8) & 0xFF, bb = b & 0xFF;
        int ca = (int) Math.round(aa + (ba - aa) * k);
        int cr = (int) Math.round(ar + (br - ar) * k);
        int cg = (int) Math.round(ag + (bg - ag) * k);
        int cb = (int) Math.round(ab + (bb - ab) * k);
        return (ca << 24) | (cr << 16) | (cg << 8) | cb;
    }

    public static ParticleDefinition parse(String id, JsonObject effectRoot) {
        if (effectRoot == null) return null;
        JsonObject effect = effectRoot.has("particle_effect") && effectRoot.get("particle_effect").isJsonObject()
            ? effectRoot.getAsJsonObject("particle_effect") : effectRoot;
        JsonObject components = effect.has("components") && effect.get("components").isJsonObject()
            ? effect.getAsJsonObject("components") : null;
        if (components == null) components = new JsonObject();
        Map<String, Curve> curves = readCurves(effect.get("curves"));

        Shape shape = Shape.POINT;
        JsonObject shapeObj = null;
        for (String key : components.keySet()) {
            if (key != null && key.startsWith("minecraft:emitter_shape_")) {
                String suffix = key.substring("minecraft:emitter_shape_".length()).toUpperCase(Locale.ROOT);
                try {
                    shape = Shape.valueOf(suffix);
                } catch (IllegalArgumentException ignored) {
                    shape = Shape.POINT;
                }
                shapeObj = component(components, key);
                break;
            }
        }
        Val[] offset = shapeObj == null ? vec(null, 0) : offsetVec(shapeObj.get("offset"), 0);
        Val radius = shapeObj == null ? Val.constant(0.5) : val(shapeObj.get("radius"), 0.5);
        Val[] halfDimensions = shapeObj == null ? vec(null, 0.5) : vec(shapeObj.get("half_dimensions"), 0.5);
        boolean surfaceOnly = shapeObj != null && flag(shapeObj, "surface_only", false);
        Val[] direction = shapeObj == null ? null : vecOrNull(shapeObj.get("direction"));

        Val spawnRate = Val.constant(4);
        Val maxParticles = Val.constant(100);
        JsonObject steady = component(components, "minecraft:emitter_rate_steady");
        JsonObject instant = component(components, "minecraft:emitter_rate_instant");
        if (steady != null) {
            spawnRate = val(steady.get("spawn_rate"), 4);
            maxParticles = val(steady.get("max_particles"), 100);
        } else if (instant != null) {
            Val count = val(instant.get("num_particles"), 4);
            spawnRate = new Val(clock -> count.eval(clock), 4);
            maxParticles = Val.constant(Math.max(20, 20));
        }

        Val lifetime = Val.constant(1);
        JsonObject lifetimeObj = component(components, "minecraft:particle_lifetime_expression");
        if (lifetimeObj != null) lifetime = val(lifetimeObj.get("max_lifetime"), 1);

        Val initialSpeed = Val.constant(0);
        JsonElement speedEl = components.get("minecraft:particle_initial_speed");
        if (speedEl != null) initialSpeed = val(speedEl, 0);

        Val initialSpin = Val.constant(0);
        Val spinRate = Val.constant(0);
        JsonObject spinObj = component(components, "minecraft:particle_initial_spin");
        if (spinObj != null) {
            initialSpin = val(spinObj.get("rotation"), 0);
            spinRate = val(spinObj.get("rotation_rate"), 0);
        }

        Val[] acceleration = vec(null, 0);
        Val drag = Val.constant(0);
        JsonObject dynamic = component(components, "minecraft:particle_motion_dynamic");
        if (dynamic != null) {
            acceleration = vec(dynamic.get("linear_acceleration"), 0);
            drag = val(dynamic.get("linear_drag_coefficient"), 0);
        }

        Val[] parametric = null;
        JsonObject parametricObj = component(components, "minecraft:particle_motion_parametric");
        if (parametricObj != null && parametricObj.has("relative_position")) {
            parametric = vec(parametricObj.get("relative_position"), 0);
        }

        Val sizeX = Val.constant(0.2);
        Val sizeY = Val.constant(0.2);
        String facing = "rotate_xyz";
        boolean hasUv = false;
        Val uvTexW = Val.constant(1);
        Val uvTexH = Val.constant(1);
        Val uvX = Val.constant(0);
        Val uvY = Val.constant(0);
        Val uvW = Val.constant(1);
        Val uvH = Val.constant(1);
        JsonObject billboard = component(components, "minecraft:particle_appearance_billboard");
        if (billboard != null) {
            JsonObject size = obj(billboard.get("size"));
            if (size != null) {
                sizeX = val(size.get("first"), sizeX.value);
                sizeY = val(size.get("second"), sizeY.value);
            }
            facing = text(billboard, "facing_camera_mode", facing);
            JsonObject uv = obj(billboard.get("uv"));
            if (uv != null) {
                hasUv = true;
                uvTexW = val(uv.get("texture_width"), 1);
                uvTexH = val(uv.get("texture_height"), 1);
                JsonObject start = obj(uv.get("uv"));
                JsonObject extent = obj(uv.get("uv_size"));
                if (start != null) {
                    uvX = val(start.get("first"), 0);
                    uvY = val(start.get("second"), 0);
                }
                if (extent != null) {
                    uvW = val(extent.get("first"), 1);
                    uvH = val(extent.get("second"), 1);
                } else {
                    uvW = Val.constant(uvTexW.value);
                    uvH = Val.constant(uvTexH.value);
                }
            }
        }

        Tint tint = readTint(components);
        boolean collision = components.has("minecraft:particle_motion_collision");

        return new ParticleDefinition(id, curves, shape, offset, radius, halfDimensions, surfaceOnly, direction,
            spawnRate, maxParticles, lifetime, initialSpeed, initialSpin, spinRate, acceleration, drag, parametric,
            sizeX, sizeY, facing, hasUv, uvTexW, uvTexH, uvX, uvY, uvW, uvH, tint, collision);
    }

    private static Val[] vecOrNull(JsonElement element) {
        if (element == null || element.isJsonNull()) return null;
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            String axis = element.getAsString().trim().toLowerCase(Locale.ROOT);
            if (axis.equals("x")) return new Val[]{Val.constant(1), Val.constant(0), Val.constant(0)};
            if (axis.equals("y")) return new Val[]{Val.constant(0), Val.constant(1), Val.constant(0)};
            if (axis.equals("z")) return new Val[]{Val.constant(0), Val.constant(0), Val.constant(1)};
            return null;
        }
        if (element.isJsonArray()) return vec(element, 1);
        return null;
    }
}
