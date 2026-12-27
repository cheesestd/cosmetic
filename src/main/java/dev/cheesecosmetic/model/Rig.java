package dev.cheesecosmetic.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Rig {
    public enum Anchor {
        ROOT("root", new double[]{0, 0, 0}),
        HEAD("head", new double[]{0, 0, 0}),
        BODY("body", new double[]{0, 0, 0}),
        CAPE("cape", new double[]{0, 0, 2}),
        RIGHT_ARM("rightArm", new double[]{-5, 2, 0}),
        LEFT_ARM("leftArm", new double[]{5, 2, 0}),
        RIGHT_LEG("rightLeg", new double[]{-1.9, 12, 0}),
        LEFT_LEG("leftLeg", new double[]{1.9, 12, 0});

        public final String id;
        public final double[] rest;

        Anchor(String id, double[] rest) {
            this.id = id;
            this.rest = rest;
        }
    }

    private static final Map<String, Anchor> BY_BONE = Map.ofEntries(
        Map.entry("root", Anchor.ROOT),
        Map.entry("cape", Anchor.CAPE),
        Map.entry("head", Anchor.HEAD),
        Map.entry("body", Anchor.BODY),
        Map.entry("arm_left", Anchor.LEFT_ARM),
        Map.entry("left_arm", Anchor.LEFT_ARM),
        Map.entry("arm_right", Anchor.RIGHT_ARM),
        Map.entry("right_arm", Anchor.RIGHT_ARM),
        Map.entry("leg_left", Anchor.LEFT_LEG),
        Map.entry("left_leg", Anchor.LEFT_LEG),
        Map.entry("leg_right", Anchor.RIGHT_LEG),
        Map.entry("right_leg", Anchor.RIGHT_LEG)
    );

    public static final class RigBone {
        public final String name;
        public final int parent;
        public final Anchor anchor;
        public final double[] offset;
        public final double[] rotation;
        public final List<Geometry.Quad> quads;
        public final String side;

        public RigBone(String name, int parent, Anchor anchor, double[] offset, double[] rotation,
                       List<Geometry.Quad> quads, String side) {
            this.name = name;
            this.parent = parent;
            this.anchor = anchor;
            this.offset = offset;
            this.rotation = rotation;
            this.quads = quads;
            this.side = side;
        }
    }

    public final List<RigBone> bones;

    private Rig(List<RigBone> bones) {
        this.bones = List.copyOf(bones);
    }

    public static Anchor anchorByName(String boneName) {
        return boneName == null ? null : BY_BONE.get(boneName.toLowerCase());
    }

    private static List<Geometry.Bone> chainOf(Geometry.Bone bone, Map<String, Geometry.Bone> byName) {
        List<Geometry.Bone> chain = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        Geometry.Bone at = bone;
        while (at != null && seen.add(at.name())) {
            chain.add(at);
            at = at.parent() != null ? byName.get(at.parent()) : null;
        }
        return chain;
    }

    private static boolean throughEmptyGroups(Geometry.Bone bone, Map<String, Geometry.Bone> byName) {
        String name = bone.parent();
        for (int depth = 0; depth < 16 && name != null && !name.equalsIgnoreCase("root"); depth++) {
            Geometry.Bone parent = byName.get(name);
            if (parent == null || !parent.quads().isEmpty()) return false;
            name = parent.parent();
        }
        return true;
    }

    private static Anchor anchorOfBone(Geometry.Bone bone, Map<String, Geometry.Bone> byName) {
        Anchor own = anchorByName(bone.name());
        if (own == null) return null;
        String parent = bone.parent() != null ? bone.parent().toLowerCase() : null;
        if (parent == null || parent.equals("root")) return own;
        return own == Anchor.CAPE && throughEmptyGroups(bone, byName) ? own : null;
    }

    public static Anchor anchorOf(Geometry.Bone bone, Map<String, Geometry.Bone> byName) {
        for (Geometry.Bone link : chainOf(bone, byName)) {
            Anchor anchor = anchorOfBone(link, byName);
            if (anchor != null) return anchor;
        }
        return null;
    }

    public static Rig build(Geometry.Mesh mesh) {
        Map<String, Geometry.Bone> byName = new HashMap<>();
        for (Geometry.Bone bone : mesh.bones()) byName.put(bone.name(), bone);
        Map<String, Integer> indexByName = new HashMap<>();
        List<RigBone> bones = new ArrayList<>();

        for (Geometry.Bone bone : mesh.bones()) {
            Anchor own = anchorOfBone(bone, byName);
            Geometry.Bone parentBone = bone.parent() != null ? byName.get(bone.parent()) : null;
            int parentIndex = (own != null || parentBone == null) ? -1 : indexByName.getOrDefault(parentBone.name(), -1);
            Anchor anchor = own != null ? own : (parentIndex < 0 ? (anchorOf(bone, byName) != null ? anchorOf(bone, byName) : Anchor.ROOT) : null);

            double[] base;
            if (parentIndex >= 0 && parentBone != null) {
                base = new double[]{
                    bone.pivot()[0] - parentBone.pivot()[0],
                    bone.pivot()[1] - parentBone.pivot()[1],
                    bone.pivot()[2] - parentBone.pivot()[2]
                };
            } else {
                base = new double[]{bone.pivot()[0], bone.pivot()[1], bone.pivot()[2]};
            }
            double[] rest = anchor != null ? anchor.rest : new double[]{0, 0, 0};
            double[] offset = parentIndex >= 0
                ? base
                : new double[]{base[0] - rest[0], base[1] - rest[1], base[2] - rest[2]};

            indexByName.put(bone.name(), bones.size());
            bones.add(new RigBone(
                bone.name(),
                parentIndex,
                parentIndex >= 0 ? null : anchor,
                offset,
                new double[]{bone.rotation()[0], bone.rotation()[1], bone.rotation()[2]},
                bone.quads(),
                bone.side()
            ));
        }
        return new Rig(bones);
    }

    public int indexOf(String boneName) {
        for (int i = 0; i < bones.size(); i++) {
            if (bones.get(i).name.equals(boneName)) return i;
        }
        return -1;
    }
}
