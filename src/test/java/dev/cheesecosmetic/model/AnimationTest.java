package dev.cheesecosmetic.model;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AnimationTest {
    private static String fixture(String name) throws Exception {
        try (InputStream in = AnimationTest.class.getResourceAsStream("/fixtures/" + name)) {
            assertNotNull(in);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void readsCrownAnimation() throws Exception {
        Map<String, Animation.Clip> clips = Animation.readAnimations(JsonParser.parseString(fixture("crown.json")));
        assertEquals(1, clips.size());
        Animation.Clip clip = clips.get("animation.crown.idle");
        assertNotNull(clip);
        assertEquals(4.0, clip.length, 1e-9);
        assertTrue(clip.loop);
        assertTrue(clip.endless);
        Animation.BoneClip crown = clip.bones.get("crown");
        assertNotNull(crown);
        assertEquals(3, crown.rotation.size());
        assertEquals(5, crown.position.size());

        Animation.BonePose at0 = Animation.poseOf(clip, "crown", 0.0);
        assertArrayEquals(new double[]{0, 0, 0}, at0.rotation(), 1e-9);
        assertEquals(0.0, at0.position()[1], 1e-9);
        Animation.BonePose atHalf = Animation.poseOf(clip, "crown", 2.0);
        assertArrayEquals(new double[]{0, 180, 0}, atHalf.rotation(), 1e-9);
        Animation.BonePose atOne = Animation.poseOf(clip, "crown", 1.0);
        assertArrayEquals(new double[]{0, 90, 0}, atOne.rotation(), 1e-9);
        assertArrayEquals(new double[]{0, -0.3, 0}, atOne.position(), 1e-9);

        Animation.BonePose wrapped = Animation.poseOf(clip, "crown", 5.0);
        assertArrayEquals(new double[]{0, 90, 0}, wrapped.rotation(), 1e-9);

        assertNull(Animation.poseOf(clip, "missing", 1.0));
    }

    @Test
    void picksClipByNameIdleOrFirst() {
        Animation.Clip first = clip("first");
        Animation.Clip idle = clip("animation.x.idle");
        Map<String, Animation.Clip> clips = new java.util.LinkedHashMap<>();
        clips.put("first", first);
        clips.put("animation.x.idle", idle);
        assertSame(first, Animation.pickClip(clips, "first"));
        assertSame(idle, Animation.pickClip(clips, null));
        assertSame(idle, Animation.pickClip(clips, "unknown"));
        assertSame(idle, Animation.pickClip(Map.of("animation.x.idle", idle), "unknown"));
    }

    private static Animation.Clip clip(String name) {
        return new Animation.Clip(name, 1, true, false, Map.of());
    }

    @Test
    void readsKeyframesInterpolationAndMolang() {
        String json = """
            {"animations":{"test":{"animation_length":2,"bones":{"bone":{
              "rotation":{"0.0":[0,0,0],"1.0":{"pre":[10,0,0],"post":[20,0,0]},"2.0":[30,0,0]},
              "position":"1 + math.sin(90) * 0",
              "scale":{"0":2,"2":1}
            }}}}}
            """;
        Map<String, Animation.Clip> clips = Animation.readAnimations(JsonParser.parseString(json));
        Animation.Clip clip = clips.get("test");
        assertNotNull(clip);
        assertEquals(2.0, clip.length, 1e-9);
        assertFalse(clip.endless);
        Animation.BonePose pose = Animation.poseOf(clip, "bone", 0.0);
        assertNotNull(pose);

        Animation.BonePose at15 = Animation.poseOf(clip, "bone", 1.5);
        assertArrayEquals(new double[]{25, 0, 0}, at15.rotation(), 1e-6);

        Animation.BonePose before = Animation.poseOf(clip, "bone", 0.75);
        assertArrayEquals(new double[]{7.5, 0, 0}, before.rotation(), 1e-6);
        assertEquals(1.0, at15.position()[0], 1e-9);
        assertEquals(1.25, at15.scale()[0], 1e-9);
    }

    @Test
    void atlasDetection() {
        assertEquals(1, Atlas.atlasFrames(64, 64, 64, 64));
        assertEquals(4, Atlas.atlasFrames(32, 128, 32, 32));
        assertEquals(1, Atlas.atlasFrames(0, 0, 64, 64));
        assertEquals(1.0, Atlas.atlasWidthShare(64, 64), 1e-9);
        assertEquals(1.0, Atlas.atlasWidthShare(128, 64), 1e-9);
        assertEquals(0.75, Atlas.atlasWidthShare(128, 96), 1e-9);
        assertEquals(1.0, Atlas.atlasWidthShare(0, 64), 1e-9);
    }

    @Test
    void molangSubset() {
        Molang.Clock clock = new Molang.Clock();
        clock.animTime = 0.25;
        clock.lifeTime = 0.5;
        assertEquals(0.25, Molang.compile("query.anim_time").eval(clock), 1e-9);
        assertEquals(1.0, Molang.compile("math.sin(90)").eval(clock), 1e-9);
        assertEquals(0.5, Molang.compile("q.anim_time * 2").eval(clock), 1e-9);
        assertEquals(5.0, Molang.compile("math.clamp(7, 0, 5)").eval(clock), 1e-9);
        assertEquals(0.0, Molang.compile("1 / 0").eval(clock), 1e-9);
        assertEquals(1.0, Molang.compile("1 < 2 && 2 <= 2 ? 1 : 0").eval(clock), 1e-9);
        assertEquals(3.0, Molang.compile("math.round(2.6)").eval(clock), 1e-9);
        assertNull(Molang.compile("x = 1"));
        assertNull(Molang.compile("a; b"));
        assertNull(Molang.compile(""));
    }

    @Test
    void catmullRomInterpolates() {
        assertEquals(1.0, Animation.catmullRom(0, 1, 2, 3, 0.0), 1e-9);
        assertEquals(2.0, Animation.catmullRom(0, 1, 2, 3, 1.0), 1e-9);
        assertEquals(1.5, Animation.catmullRom(0, 1, 2, 3, 0.5), 1e-9);
    }
}
