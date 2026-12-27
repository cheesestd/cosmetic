package dev.cheesecosmetic.model;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RigTest {
    private static Geometry.Mesh mesh(String bonesJson) {
        String json = "{\"geometry\":{\"minecraft:geometry\":[{\"description\":{\"texture_width\":64,\"texture_height\":64},\"bones\":[" + bonesJson + "]}]}}";
        Geometry.Mesh mesh = Geometry.readMesh(JsonParser.parseString(json), 0);
        assertNotNull(mesh);
        return mesh;
    }

    @Test
    void mapsBoneNamesToPlayerAnchors() {
        Geometry.Mesh mesh = mesh("""
            {"name":"root"},
            {"name":"body","parent":"root","pivot":[0,24,0]},
            {"name":"head","parent":"root","pivot":[0,24,0]},
            {"name":"arm_left","parent":"root","pivot":[5,22,0]},
            {"name":"arm_right","parent":"root","pivot":[-5,22,0]},
            {"name":"leg_left","parent":"root","pivot":[1.9,12,0]},
            {"name":"leg_right","parent":"root","pivot":[-1.9,12,0]},
            {"name":"cape_group","parent":"root"},
            {"name":"cape","parent":"cape_group"},
            {"name":"hat","parent":"head","pivot":[0,26,0]}
            """);
        Rig rig = Rig.build(mesh);
        assertEquals(10, rig.bones.size());
        assertEquals(Rig.Anchor.ROOT, rig.bones.get(0).anchor);
        assertEquals(Rig.Anchor.BODY, rig.bones.get(1).anchor);
        assertEquals(Rig.Anchor.HEAD, rig.bones.get(2).anchor);
        assertEquals(Rig.Anchor.LEFT_ARM, rig.bones.get(3).anchor);
        assertEquals(Rig.Anchor.RIGHT_ARM, rig.bones.get(4).anchor);
        assertEquals(Rig.Anchor.LEFT_LEG, rig.bones.get(5).anchor);
        assertEquals(Rig.Anchor.RIGHT_LEG, rig.bones.get(6).anchor);
        assertNull(rig.bones.get(7).anchor, "empty helper groups stay parented");
        assertEquals(Rig.Anchor.CAPE, rig.bones.get(8).anchor, "cape through empty groups becomes an anchor");
        assertNull(rig.bones.get(9).anchor);
        assertEquals(2, rig.bones.get(9).parent, "hat follows the head joint");

        assertArrayEquals(new double[]{0, 0, 0}, rig.bones.get(2).offset, 1e-9);

        assertArrayEquals(new double[]{0, 0, 0}, rig.bones.get(3).offset, 1e-9);
        Geometry.Mesh torso = mesh("""
            {"name":"body","pivot":[0,12,0],"cubes":[{"origin":[-4,12,-2],"size":[8,12,4],"uv":[0,0]}]}
            """);
        Rig torsoRig = Rig.build(torso);
        assertEquals(Rig.Anchor.BODY, torsoRig.bones.get(0).anchor);
        assertArrayEquals(new double[]{0, 12, 0}, torsoRig.bones.get(0).offset, 1e-9);

        assertArrayEquals(new double[]{0, -2, 0}, rig.bones.get(9).offset, 1e-9);
    }

    @Test
    void boneBelowAnchoredParentIsParented() {
        Geometry.Mesh mesh = mesh("""
            {"name":"head","pivot":[0,24,0]},
            {"name":"hair","parent":"head","pivot":[0,30,0],"cubes":[{"origin":[-4,29,-4],"size":[8,4,8],"uv":[0,0]}]}
            """);
        Rig rig = Rig.build(mesh);
        assertEquals(2, rig.bones.size());
        assertEquals(Rig.Anchor.HEAD, rig.bones.get(0).anchor);
        assertNull(rig.bones.get(1).anchor);
        assertEquals(0, rig.bones.get(1).parent);
        assertArrayEquals(new double[]{0, -6, 0}, rig.bones.get(1).offset, 1e-9);
        assertEquals(6, rig.bones.get(1).quads.size());
    }

    @Test
    void hiddenJointsHonourHidesSideAndParents() {
        List<Cover.CoverBone> bones = List.of(
            new Cover.CoverBone("root", -1, null),
            new Cover.CoverBone("left_wing", 0, "left"),
            new Cover.CoverBone("right_wing", 0, "right"),
            new Cover.CoverBone("left_feather", 1, null),
            new Cover.CoverBone("outer", 0, null)
        );
        Cover.PieceCover cover = new Cover.PieceCover(Set.of("outer"), "left");
        boolean[] hidden = Cover.hiddenJoints(bones, cover);
        assertFalse(hidden[0]);
        assertFalse(hidden[1]);
        assertTrue(hidden[2], "right side is hidden when the worn item uses the left side");
        assertFalse(hidden[3]);
        assertTrue(hidden[4], "bone listed in hides is hidden");

        boolean[] child = Cover.hiddenJoints(List.of(new Cover.CoverBone("a", -1, null), new Cover.CoverBone("b", 0, null)), new Cover.PieceCover(Set.of("a"), null));
        assertTrue(child[0]);
        assertTrue(child[1]);

        boolean[] fallback = Cover.hiddenJoints(List.of(new Cover.CoverBone("l", -1, "left"), new Cover.CoverBone("r", -1, "right")), new Cover.PieceCover(Set.of(), "right"));
        assertTrue(fallback[0]);
        assertFalse(fallback[1]);
    }
}
