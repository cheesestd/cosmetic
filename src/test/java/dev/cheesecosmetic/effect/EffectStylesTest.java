package dev.cheesecosmetic.effect;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class EffectStylesTest {
    @Test
    void buildsEveryKillStyle() {
        String[] styles = {"lightning", "burst", "confetti", "shards", "pillar", "ringFlash", "frag", "glitch",
            "soul", "snap", "blood", "pixels", "tombstone", "storm", "ragdoll", "angel", "waves", "salute",
            "flame", "combo", "freeze", "galaxy", "spark", "epochPillar", "rift"};
        for (String style : styles) {
            KillScenes.Scene scene = KillScenes.build(style);
            assertEquals(style, scene.style());
            assertFalse(scene.parts().isEmpty(), "particles for " + style);
            assertTrue(scene.duration() > 0);
            assertNotNull(scene.parts().get(0).stateAt(scene.parts().get(0).born + 10));
        }
        assertEquals("burst", KillScenes.build("unknown").style());
        assertEquals("epochPillar", KillScenes.build("millaPillar").style());
    }

    @Test
    void collectsEveryAuraStyle() {
        String[] styles = {"spiral", "rings", "orbit", "hearts", "star", "tornado", "halo", "hat", "ghostHat",
            "tentacles", "wings"};
        for (String style : styles) {
            List<AuraStyles.Dot> dots = AuraStyles.collect(style, 1.25, 2500L);
            assertFalse(dots.isEmpty(), "dots for " + style);
            for (AuraStyles.Dot dot : dots) {
                assertTrue(dot.alpha() >= 0);
                assertTrue(Double.isFinite(dot.x()) && Double.isFinite(dot.y()) && Double.isFinite(dot.z()));
            }
        }
    }
}
