package dev.cheesecosmetic.model;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class GeometryTest {
    private static String fixture(String name) throws Exception {
        try (InputStream in = GeometryTest.class.getResourceAsStream("/fixtures/" + name)) {
            assertNotNull(in, "fixture " + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void parsesReferenceGlassesModel() throws Exception {
        Geometry.Mesh mesh = Geometry.readMesh(JsonParser.parseString(fixture("geometry.3d_glasses.json")), 0.0);
        assertNotNull(mesh);
        assertEquals(36, mesh.textureWidth());
        assertEquals(36, mesh.textureHeight());
        assertEquals(3, mesh.bones().size());
        assertEquals("root", mesh.bones().get(0).name());
        assertEquals("head", mesh.bones().get(1).name());

        Geometry.Bone glasses = mesh.bones().get(2);
        assertEquals("3d_glasses", glasses.name());
        assertEquals("head", glasses.parent());
        assertArrayEquals(new double[]{0, Geometry.BODY_HEIGHT - 26, 0}, glasses.pivot());
        assertEquals(6, glasses.quads().size());

        Geometry.Quad north = glasses.quads().get(0);
        assertArrayEquals(new double[]{
            4.5, -4, -4.5,
            -4.5, -4, -4.5,
            -4.5, 1, -4.5,
            4.5, 1, -4.5
        }, north.positions(), 1e-9);
        assertArrayEquals(new double[]{
            18 / 36.0, 9 / 36.0,
            9 / 36.0, 9 / 36.0,
            9 / 36.0, 14 / 36.0,
            18 / 36.0, 14 / 36.0
        }, north.uvs(), 1e-9);

        for (Geometry.Quad quad : glasses.quads()) {
            assertEquals(12, quad.positions().length);
            assertEquals(8, quad.uvs().length);
        }
    }

    @Test
    void skipsBoundingBoxesAndOutsideFaces() {
        String json = """
            {"geometry":{"minecraft:geometry":[{"description":{"texture_width":16,"texture_height":16},"bones":[
              {"name":"bbox_root","pivot":[0,0,0],"cubes":[{"origin":[0,0,0],"size":[1,1,1],"uv":[0,0]}]},
              {"name":"tiny","pivot":[0,0,0],"cubes":[
                {"origin":[0,0,0],"size":[0,0,0],"uv":[0,0]},
                {"origin":[-1,0,-1],"size":[1,1,1],"uv":[16,16]}
              ]}
            ]}]}}
            """;
        Geometry.Mesh mesh = Geometry.readMesh(JsonParser.parseString(json), 0);
        assertNotNull(mesh);
        assertEquals(2, mesh.bones().size());
        assertTrue(mesh.bones().get(0).quads().isEmpty(), "bbox_ bones are never drawn");

        assertTrue(mesh.bones().get(1).quads().isEmpty());
    }

    @Test
    void appliesInflateAndMirror() {
        String json = """
            {"geometry":{"format_version":"1.12.0","minecraft:geometry":[{"description":{"texture_width":32,"texture_height":32},"bones":[
              {"name":"head","pivot":[0,24,0],"cubes":[{"origin":[-4,24,-4],"size":[8,8,8],"uv":[0,0],"mirror":true,"inflate":0.25}]}
            ]}]}}
            """;
        Geometry.Mesh normal = Geometry.readMesh(JsonParser.parseString(json), 0.5);
        Geometry.Mesh plain = Geometry.readMesh(JsonParser.parseString(json.replace("\"mirror\":true,\"inflate\":0.25", "\"mirror\":false,\"inflate\":0")), 0);
        assertNotNull(normal);
        assertNotNull(plain);
        assertEquals(6, normal.bones().get(0).quads().size());

        double minXNormal = Double.MAX_VALUE, minXPlain = Double.MAX_VALUE;
        for (Geometry.Quad q : normal.bones().get(0).quads()) for (int i = 0; i < 4; i++) minXNormal = Math.min(minXNormal, q.positions()[i * 3]);
        for (Geometry.Quad q : plain.bones().get(0).quads()) for (int i = 0; i < 4; i++) minXPlain = Math.min(minXPlain, q.positions()[i * 3]);
        assertEquals(-4.75, minXNormal, 1e-9);
        assertEquals(-4.0, minXPlain, 1e-9);

        Geometry.Quad northNormal = normal.bones().get(0).quads().get(0);
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            minX = Math.min(minX, northNormal.positions()[i * 3]);
            maxX = Math.max(maxX, northNormal.positions()[i * 3]);
        }
        assertEquals(-4.75, minX, 1e-9);
        assertEquals(4.75, maxX, 1e-9);
        assertEquals(-4.75, northNormal.positions()[0], 1e-9);
    }

    @Test
    void skinLayerInflateGetsClearance() {
        String json = """
            {"geometry":{"minecraft:geometry":[{"description":{"texture_width":64,"texture_height":64},"bones":[
              {"name":"head","pivot":[0,24,0],"cubes":[{"origin":[-4,24,-4],"size":[8,8,8],"uv":[0,0]}]}
            ]}]}}
            """;

        Geometry.Mesh mesh = Geometry.readMesh(JsonParser.parseString(json), 0.25);
        assertNotNull(mesh);
        double minX = Double.MAX_VALUE;
        for (Geometry.Quad q : mesh.bones().get(0).quads()) for (int i = 0; i < 4; i++) minX = Math.min(minX, q.positions()[i * 3]);
        assertEquals(-4.26, minX, 1e-9);
    }
}
