package dev.cheesecosmetic.model;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.cheesecosmetic.client.LocalDev;
import dev.cheesecosmetic.data.CatalogItem;
import dev.cheesecosmetic.data.CosmeticCatalog;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class RealAssetsSmokeTest {
    private static final Path ROOT = Path.of("D:/launcher/cosmetic-source/assets/epoch");

    @Test
    void parsesEveryModelAndAnimationFromCosmeticSource() throws Exception {
        Path models = ROOT.resolve("cosmetics/models");
        assumeTrue(Files.isDirectory(models), "cosmetic-source not present");
        int files = 0, parsed = 0, withClips = 0, bones = 0, quads = 0;
        try (Stream<Path> stream = Files.list(models)) {
            for (Path file : (Iterable<Path>) stream.filter(p -> p.toString().endsWith(".json"))::iterator) {
                files++;
                JsonElement root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                JsonElement geometry = root.isJsonObject() && root.getAsJsonObject().has("geometry")
                    ? root.getAsJsonObject().get("geometry") : root;
                Geometry.Mesh mesh;
                try {
                    mesh = Geometry.readMesh(geometry, 0.02);
                } catch (Throwable t) {
                    throw new AssertionError("parser crashed on " + file.getFileName(), t);
                }
                if (mesh != null && !mesh.bones().isEmpty()) {
                    parsed++;
                    bones += mesh.bones().size();
                    Rig rig = Rig.build(mesh);
                    assertNotNull(rig);
                    for (Geometry.Bone bone : mesh.bones()) quads += bone.quads().size();
                }
                if (root.isJsonObject() && root.getAsJsonObject().has("animations")) {
                    var clips = Animation.readAnimations(root.getAsJsonObject().get("animations"));
                    if (!clips.isEmpty()) {
                        withClips++;
                        for (Animation.Clip clip : clips.values()) Animation.pickClip(clips, clip.name);
                    }
                }
            }
        }
        assertTrue(files > 900, "expected the full model set, got " + files);
        assertTrue(parsed > 950, "parsed " + parsed + " of " + files);
        assertTrue(withClips > 200, "animations parsed: " + withClips);
        assertTrue(bones > 2000 && quads > 5000);
    }

    @Test
    void convertsTheRealCatalogAndDemoOutfit() {
        assumeTrue(Files.isRegularFile(ROOT.resolve("catalog.json")), "cosmetic-source not present");
        CosmeticCatalog catalog;
        try {
            catalog = LocalDev.loadCatalog(ROOT);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        assertTrue(catalog.items().size() > 800, "converted " + catalog.items().size());
        int withMasks = 0, withVariants = 0, withHides = 0, withArmor = 0;
        for (CatalogItem item : catalog.items()) {
            if (!item.maskAssets.isEmpty()) withMasks++;
            if (!item.variants.isEmpty()) withVariants++;
            if (!item.hides.isEmpty()) withHides++;
            if (item.hidesAllArmor || !item.hidesArmor.isEmpty() || item.hidesHelmet) withArmor++;
            for (CatalogItem.Variant variant : item.variants) {
                assertNotNull(variant.name);
                assertTrue(variant.textureAsset != null || item.textureAsset != null, item.id + " variant without texture");
            }
        }
        assertTrue(withMasks > 200, "items with masks: " + withMasks);
        assertTrue(withVariants > 300, "items with variants: " + withVariants);
        assertTrue(withHides > 400, "items with hides: " + withHides);
        assertTrue(withArmor > 100, "items hiding armor: " + withArmor);
        List<dev.cheesecosmetic.data.CosmeticSet.WornItem> demo = LocalDev.demoOutfit(catalog);
        assertFalse(demo.isEmpty(), "demo outfit should resolve in the real catalog");
    }
}
