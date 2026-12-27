package dev.cheesecosmetic.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;

public final class Geometry {
    public static final double BODY_HEIGHT = 24.0;
    private static final double[] SKIN_LAYERS = {0.25, 0.5};
    private static final double SKIN_LAYER_CLEARANCE = 0.01;
    private static final double EDGE = 1e-4;

    private enum Face {
        NORTH("north"), SOUTH("south"), EAST("east"), WEST("west"), UP("up"), DOWN("down");

        final String key;

        Face(String key) {
            this.key = key;
        }
    }

    private static final Face[] FACES = {Face.NORTH, Face.SOUTH, Face.EAST, Face.WEST, Face.UP, Face.DOWN};
    private static final int[][] FACE_CORNERS = {
        {6, 2, 0, 4},
        {3, 7, 5, 1},
        {7, 6, 4, 5},
        {2, 3, 1, 0},
        {7, 3, 2, 6},
        {4, 0, 1, 5},
    };

    public record Quad(double[] positions, double[] uvs) {
    }

    public record Bone(String name, String parent, double[] pivot, double[] rotation, List<Quad> quads, String side) {
        public boolean hasSide() {
            return side != null;
        }
    }

    public record Mesh(int textureWidth, int textureHeight, List<Bone> bones) {
    }

    private Geometry() {
    }

    static double d(JsonElement element, double def) {
        if (element == null || element.isJsonNull()) return def;
        if (element.isJsonPrimitive()) {
            JsonPrimitive p = element.getAsJsonPrimitive();
            if (p.isNumber()) {
                double v = p.getAsDouble();
                return Double.isFinite(v) ? v : def;
            }
            if (p.isString()) {
                try {
                    double v = Double.parseDouble(p.getAsString().trim());
                    return Double.isFinite(v) ? v : def;
                } catch (NumberFormatException ignored) {
                    return def;
                }
            }
        }
        return def;
    }

    static double[] vector(JsonElement element, double def, int size) {
        double[] out = new double[size];
        for (int i = 0; i < size; i++) out[i] = def;
        if (element != null && element.isJsonArray()) {
            JsonArray arr = element.getAsJsonArray();
            for (int i = 0; i < size && i < arr.size(); i++) out[i] = d(arr.get(i), def);
        }
        return out;
    }

    static boolean truthy(JsonElement element) {
        if (element == null || element.isJsonNull()) return false;
        if (!element.isJsonPrimitive()) return false;
        JsonPrimitive p = element.getAsJsonPrimitive();
        if (p.isBoolean()) return p.getAsBoolean();
        if (p.isNumber()) return p.getAsDouble() != 0.0;
        return false;
    }

    static double flipY(double y) {
        return BODY_HEIGHT - y;
    }

    private static double radians(double degrees) {
        return degrees * Math.PI / 180.0;
    }

    private static double[] turnInModel(double[] point, double[] pivot, double[] angles) {
        double x = point[0] - pivot[0];
        double y = point[1] - pivot[1];
        double z = point[2] - pivot[2];

        double cos = Math.cos(radians(angles[0]));
        double sin = Math.sin(radians(angles[0]));
        double ny = y * cos - z * sin;
        double nz = y * sin + z * cos;
        y = ny;
        z = nz;
        cos = Math.cos(radians(angles[1]));
        sin = Math.sin(radians(angles[1]));
        double nx = x * cos + z * sin;
        nz = -x * sin + z * cos;
        x = nx;
        z = nz;
        cos = Math.cos(radians(angles[2]));
        sin = Math.sin(radians(angles[2]));
        nx = x * cos - y * sin;
        ny = x * sin + y * cos;
        x = nx;
        y = ny;
        return new double[]{x + pivot[0], y + pivot[1], z + pivot[2]};
    }

    private static double[] boxUv(Face face, double u, double v, double[] size) {
        double sx = Math.abs(size[0]);
        double sy = Math.abs(size[1]);
        double sz = Math.abs(size[2]);
        switch (face) {
            case UP:
                return new double[]{u + sz, v, u + sz + sx, v + sz};
            case DOWN:
                return new double[]{u + sz + sx, v + sz, u + sz + sx + sx, v};
            case WEST:
                return new double[]{u, v + sz, u + sz, v + sz + sy};
            case NORTH:
                return new double[]{u + sz, v + sz, u + sz + sx, v + sz + sy};
            case EAST:
                return new double[]{u + sz + sx, v + sz, u + sz + sx + sz, v + sz + sy};
            default:
                return new double[]{u + sz + sx + sz, v + sz, u + sz + sx + sz + sx, v + sz + sy};
        }
    }

    private static Face fileFace(Face face) {
        if (face == Face.EAST) return Face.WEST;
        if (face == Face.WEST) return Face.EAST;
        return face;
    }

    private static double[] defaultExtent(Face face, double[] size) {
        if (face == Face.UP || face == Face.DOWN) return new double[]{size[0], size[2]};
        if (face == Face.EAST || face == Face.WEST) return new double[]{size[2], size[1]};
        return new double[]{size[0], size[1]};
    }

    public static boolean faceOutside(double[] rect, int texW, int texH) {
        double u1 = rect[0], v1 = rect[1], u2 = rect[2], v2 = rect[3];
        return Math.max(u1, u2) / texW <= EDGE
            || Math.min(u1, u2) / texW >= 1.0 - EDGE
            || Math.max(v1, v2) / texH <= EDGE
            || Math.min(v1, v2) / texH >= 1.0 - EDGE;
    }

    private static double[] faceRect(JsonObject cube, Face face, double[] size) {
        JsonElement uv = cube.get("uv");
        if (uv != null && uv.isJsonObject()) {
            JsonObject perFace = uv.getAsJsonObject();
            JsonElement body = perFace.get(fileFace(face).key);
            if (body == null || body.isJsonNull()) return null;
            if (!body.isJsonObject()) return null;
            JsonObject obj = body.getAsJsonObject();
            JsonElement uvArr = obj.get("uv");
            if (uvArr == null || uvArr.isJsonNull()) return null;
            double u = d(uvArr.isJsonArray() ? uvArr.getAsJsonArray().get(0) : null, 0);
            double v = d(uvArr.isJsonArray() && uvArr.getAsJsonArray().size() > 1 ? uvArr.getAsJsonArray().get(1) : null, 0);
            JsonElement sizeEl = obj.get("uv_size");
            double[] ext = defaultExtent(face, size);
            double sw = ext[0], sh = ext[1];
            if (sizeEl != null && sizeEl.isJsonArray()) {
                JsonArray a = sizeEl.getAsJsonArray();
                if (a.size() > 0) sw = d(a.get(0), 0);
                if (a.size() > 1) sh = d(a.get(1), 0);
            }
            return new double[]{u, v, u + sw, v + sh};
        }
        double u = 0, v = 0;
        if (uv != null && uv.isJsonArray()) {
            JsonArray a = uv.getAsJsonArray();
            if (a.size() > 0) u = d(a.get(0), 0);
            if (a.size() > 1) v = d(a.get(1), 0);
        }
        return boxUv(face, u, v, size);
    }

    private static double cubeInflate(double own, double extra) {
        double total = own + extra;
        for (double layer : SKIN_LAYERS) {
            if (Math.abs(total - layer) < 0.005) return total + SKIN_LAYER_CLEARANCE;
        }
        return total;
    }

    private static List<Quad> cubeQuads(JsonObject cube, JsonObject bone, double[] bonePivot, int texW, int texH, double extraInflate) {
        double[] origin = vector(cube.get("origin"), 0, 3);
        double[] size = vector(cube.get("size"), 0, 3);
        double inflate = cubeInflate(d(cube.get("inflate"), 0), extraInflate);
        JsonElement uv = cube.get("uv");
        boolean perFace = uv != null && uv.isJsonObject();
        boolean mirror = (truthy(cube.get("mirror")) || truthy(bone.get("mirror"))) && !perFace;

        double x0 = origin[0] - inflate;
        double x1 = origin[0] + size[0] + inflate;
        double y0 = origin[1] - inflate;
        double y1 = origin[1] + size[1] + inflate;
        double z0 = origin[2] - inflate;
        double z1 = origin[2] + size[2] + inflate;
        if (mirror) {
            double swap = x0;
            x0 = x1;
            x1 = swap;
        }

        double[][] corners = new double[8][];
        for (int xi = 0; xi < 2; xi++) {
            for (int yi = 0; yi < 2; yi++) {
                for (int zi = 0; zi < 2; zi++) {
                    corners[xi * 4 + yi * 2 + zi] = new double[]{xi == 0 ? x0 : x1, yi == 0 ? y0 : y1, zi == 0 ? z0 : z1};
                }
            }
        }

        JsonElement spinEl = cube.get("rotation");
        if (spinEl != null && spinEl.isJsonArray()) {
            double[] spin = vector(spinEl, 0, 3);
            if (spin[0] != 0 || spin[1] != 0 || spin[2] != 0) {
                JsonElement pivotEl = cube.get("pivot");
                double[] pivotOfCube = pivotEl != null && pivotEl.isJsonArray()
                    ? vector(pivotEl, 0, 3)
                    : new double[]{origin[0] + size[0] / 2.0, origin[1] + size[1] / 2.0, origin[2] + size[2] / 2.0};
                double[] angles = {-spin[0], spin[1], -spin[2]};
                for (double[] corner : corners) {
                    double[] turned = turnInModel(corner, pivotOfCube, angles);
                    System.arraycopy(turned, 0, corner, 0, 3);
                }
            }
        }
        for (double[] corner : corners) {
            corner[0] -= bonePivot[0];
            corner[1] = flipY(corner[1]) - bonePivot[1];
            corner[2] -= bonePivot[2];
        }

        List<Quad> quads = new ArrayList<>();
        for (int f = 0; f < FACES.length; f++) {
            Face face = FACES[f];
            int[] order = FACE_CORNERS[f];
            double[] rect = faceRect(cube, face, size);
            if (rect == null || faceOutside(rect, texW, texH)) continue;
            double u1 = rect[0], v1 = rect[1], u2 = rect[2], v2 = rect[3];
            double[][] uv4 = {
                {u2 / texW, v1 / texH},
                {u1 / texW, v1 / texH},
                {u1 / texW, v2 / texH},
                {u2 / texW, v2 / texH},
            };
            double[] positions = new double[12];
            double[] uvs = new double[8];
            for (int at = 0; at < 4; at++) {
                int from = mirror ? 3 - at : at;
                double[] corner = corners[order[from]];
                positions[at * 3] = corner[0];
                positions[at * 3 + 1] = corner[1];
                positions[at * 3 + 2] = corner[2];
                uvs[at * 2] = uv4[from][0];
                uvs[at * 2 + 1] = uv4[from][1];
            }
            quads.add(new Quad(positions, uvs));
        }
        return quads;
    }

    public static boolean isBoundingBox(String boneName) {
        return boneName != null && boneName.startsWith("bbox_");
    }

    private static JsonObject geometryBody(JsonElement source) {
        if (source == null || !source.isJsonObject()) return null;
        JsonObject root = source.getAsJsonObject();
        JsonElement wrapped = root.get("minecraft:geometry");
        if (wrapped == null || wrapped.isJsonNull()) wrapped = root.get("geometry");
        if (wrapped == null || wrapped.isJsonNull()) return root;
        if (wrapped.isJsonArray()) {
            JsonArray a = wrapped.getAsJsonArray();
            if (a.size() > 0 && a.get(0).isJsonObject()) return a.get(0).getAsJsonObject();
            return null;
        }
        if (wrapped.isJsonObject()) {
            JsonObject obj = wrapped.getAsJsonObject();
            if (obj.has("minecraft:geometry")) {
                JsonElement inner = obj.get("minecraft:geometry");
                if (inner.isJsonArray()) {
                    JsonArray a = inner.getAsJsonArray();
                    if (a.size() > 0 && a.get(0).isJsonObject()) return a.get(0).getAsJsonObject();
                }
                return null;
            }
            return root;
        }
        return root;
    }

    public static Mesh readMesh(JsonElement source, double extraInflate) {
        JsonObject geometry = geometryBody(source);
        if (geometry == null) return null;

        JsonObject description = geometry.has("description") && geometry.get("description").isJsonObject()
            ? geometry.getAsJsonObject("description") : new JsonObject();
        double tw = d(description.get("texture_width"), 0);
        double th = d(description.get("texture_height"), 0);
        int texW = (int) (tw != 0 ? tw : 64);
        int texH = (int) (th != 0 ? th : 64);

        JsonElement bonesEl = geometry.get("bones");
        if (bonesEl == null || !bonesEl.isJsonArray()) return null;
        JsonArray rawBones = bonesEl.getAsJsonArray();
        if (rawBones.isEmpty()) return null;

        List<Bone> bones = new ArrayList<>(rawBones.size());
        for (JsonElement boneEl : rawBones) {
            if (boneEl == null || !boneEl.isJsonObject()) {
                bones.add(new Bone("", null, new double[]{0, 0, 0}, new double[]{0, 0, 0}, List.of(), null));
                continue;
            }
            JsonObject bone = boneEl.getAsJsonObject();
            double[] rawPivot = vector(bone.get("pivot"), 0, 3);
            double[] pivot = {rawPivot[0], flipY(rawPivot[1]), rawPivot[2]};
            double[] rotation = vector(bone.get("rotation"), 0, 3);
            String name = string(bone.get("name"), "");
            String parent = bone.has("parent") && !bone.get("parent").isJsonNull() ? string(bone.get("parent"), null) : null;
            String side = null;
            JsonElement sideEl = bone.get("side");
            if (sideEl != null && sideEl.isJsonPrimitive() && sideEl.getAsJsonPrimitive().isString()) {
                String trimmed = sideEl.getAsString().trim();
                if (!trimmed.isEmpty()) side = trimmed.toLowerCase();
            }

            List<Quad> quads = new ArrayList<>();
            if (!isBoundingBox(name)) {
                JsonElement cubesEl = bone.get("cubes");
                if (cubesEl != null && cubesEl.isJsonArray()) {
                    for (JsonElement cubeEl : cubesEl.getAsJsonArray()) {
                        if (cubeEl == null || !cubeEl.isJsonObject()) continue;
                        JsonObject cube = cubeEl.getAsJsonObject();
                        double[] size = vector(cube.get("size"), 0, 3);
                        boolean any = false;
                        for (double sideLength : size) {
                            if (sideLength != 0) {
                                any = true;
                                break;
                            }
                        }
                        if (!any) continue;
                        quads.addAll(cubeQuads(cube, bone, pivot, texW, texH, extraInflate));
                    }
                }
            }
            bones.add(new Bone(name, parent, pivot, rotation, List.copyOf(quads), side));
        }
        return new Mesh(texW, texH, List.copyOf(bones));
    }

    private static String string(JsonElement element, String def) {
        if (element == null || element.isJsonNull()) return def;
        if (element.isJsonPrimitive()) return element.getAsString();
        return def;
    }
}
