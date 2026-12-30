package dev.cheesecosmetic.model;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ParticleDefinitionTest {
    private static final Path SOURCE = Path.of("D:/launcher/cosmetic-source/assets/epoch/cosmetics/models/geometry.cherry_blossom_particles.json");

    @Test
    void bundledParticleDefinitionsLoad() {
        ParticleDefinition def = ParticleRepository.get("essential:cherry_blossom_particles");
        assertNotNull(def, "bundled cherry blossom particle definition");
        assertEquals(ParticleDefinition.Shape.DISC, def.shape);
        assertTrue(def.surfaceOnly);
        assertTrue(def.curves.containsKey("variable.fade"));
        assertNotNull(def.tint);

        Molang.Clock clock = new Molang.Clock();
        clock.vars = new java.util.HashMap<>(Map.of(
            "variable.particle_age", 1.0,
            "variable.particle_lifetime", 5.0
        ));
        clock.vars.put("variable.fade", def.curves.get("variable.fade").eval(clock));
        clock.random = () -> 0.5;
        assertTrue(def.spawnRate.eval(clock) > 0.0);
        assertTrue(def.maxParticles.eval(clock) >= 100.0);
        assertTrue(def.lifetime.eval(clock) >= 4.0 && def.lifetime.eval(clock) <= 6.0);
        assertTrue(def.sizeX.eval(clock) > 0.0);
        assertEquals(0xFFFFFFFF, def.tint.color(clock));
    }

    @Test
    void particleOnlyAnimationIsKept() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.isRegularFile(SOURCE), "cosmetic source missing");
        JsonObject root = JsonParser.parseString(Files.readString(SOURCE, StandardCharsets.UTF_8)).getAsJsonObject();
        JsonElement animations = root.get("animations");
        Map<String, Animation.Clip> clips = Animation.readAnimations(animations);
        assertEquals(1, clips.size());
        Animation.Clip clip = clips.values().iterator().next();
        assertEquals(1.0, clip.length, 1e-9);
        assertTrue(clip.bones.isEmpty());
        assertEquals(1, clip.particles.size());
        assertEquals("essential:cherry_blossom_particles", clip.particles.get(0).effect());
    }
}
