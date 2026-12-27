package dev.cheesecosmetic.client;

import static org.junit.jupiter.api.Assertions.*;

import dev.cheesecosmetic.data.CatalogItem;
import dev.cheesecosmetic.data.CosmeticCatalog;
import dev.cheesecosmetic.data.CosmeticSet;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalDevTest {
    @TempDir
    Path root;

    private void write(String rel, String content) throws Exception {
        Path file = root.resolve(rel);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
    }

    @Test
    void convertsMillidaCatalogToLocalAssets() throws Exception {
        write("catalog.json", """
            {"items":[
              {"id":"DEMON_ONESIE","name":"Demon","slot":"FULL_BODY","model":"geometry.demon_onesie","texture":"https://cdn.millida.net/x.png",
               "hidesArmor":["HEAD","CHEST"],"hidesHelmet":true,"hides":{"HAT":["hat"]},"side":"right",
               "variants":[
                 {"name":"black","texture":"https://cdn/x.png","title":"Black","color":"000000","price":150,"rarity":"EPIC","code":"DEMON_ONESIE~black"},
                 {"name":"white","texture":"https://cdn/y.png"}
               ],
               "masks":{"steve":"https://cdn/m1.png","alex":"https://cdn/m2.png","steve.left":"https://cdn/m3.png"}},
              {"id":"NO_TEX","name":"No texture","slot":"PET","model":"geometry.none"}
            ]}
            """);
        write("cosmetics/textures/DEMON_ONESIE.png", "png");
        write("cosmetics/textures/DEMON_ONESIE_white.png", "png");
        write("emissive/DEMON_ONESIE.png", "png");
        write("emissive/DEMON_ONESIE_black.png", "png");
        write("masks/DEMON_ONESIE_steve.png", "png");
        write("masks/DEMON_ONESIE_alex.png", "png");

        CosmeticCatalog catalog = LocalDev.loadCatalog(root);
        assertEquals(1, catalog.items().size(), "items without a drawable texture are skipped");
        CatalogItem item = catalog.find("DEMON_ONESIE");
        assertNotNull(item);
        assertEquals("loc:cosmetics/textures/DEMON_ONESIE.png", item.textureAsset);
        assertEquals("loc:emissive/DEMON_ONESIE.png", item.glowAsset);
        assertEquals(2, item.variants.size());
        assertEquals("loc:emissive/DEMON_ONESIE_black.png", item.variants.get(0).glowAsset);
        assertEquals("loc:cosmetics/textures/DEMON_ONESIE.png", item.variants.get(0).textureAsset, "black has no own file -> base texture");
        assertEquals("loc:cosmetics/textures/DEMON_ONESIE_white.png", item.variants.get(1).textureAsset);
        assertEquals("loc:masks/DEMON_ONESIE_steve.png", item.maskAssets.get("steve"));
        assertEquals("loc:masks/DEMON_ONESIE_alex.png", item.maskAssets.get("alex"));
        assertNull(item.maskAssets.get("steve.left"), "missing mask file is omitted");
        assertTrue(item.hidesArmorSlot("HEAD"));
        assertTrue(item.hidesArmorSlot("CHEST"));
        assertFalse(item.hidesArmorSlot("LEGS"));
        assertTrue(item.hidesHelmet);
        assertEquals(List.of("hat"), item.hides.get("HAT"));
        assertEquals("right", item.side);
        assertEquals("geometry.demon_onesie", item.model);
    }

    @Test
    void resolvesLocalAssetsSafely() throws Exception {
        write("assets/0123456789abcdef0123456789abcdef", "model-asset-bytes");
        write("models/geometry.test.json", "{\"geometry\":{}}");
        write("equipped.json", "{\"players\":{\"11111111-2222-3333-4444-555555555555\":[{\"id\":\"A\",\"slot\":\"HAT\"}]}}");

        assertEquals("model-asset-bytes", new String(LocalDev.readLimited(root.resolve("assets/0123456789abcdef0123456789abcdef"), 1024)));
        Map<String, CosmeticSet> sets = LocalDev.loadEquipped(root.resolve("equipped.json"), 7L);
        assertNotNull(sets);
        assertEquals("A", sets.get("11111111-2222-3333-4444-555555555555").items.get(0).id);
        assertNull(LocalDev.loadEquipped(root.resolve("missing.json"), 7L));
        assertTrue(LocalDev.loadModel(root, "geometry.test") != null);
        assertNull(LocalDev.loadModel(root, "../evil"));
        assertNull(LocalDev.localAssetPath(root, "loc:../../etc/passwd"));
        assertNull(LocalDev.localAssetPath(root, "loc:cosmetics/../../../secret.png"));
    }

    @Test
    void demoOutfitUsesKnownCatalogItems() {
        String json = """
            {"items":[
              {"id":"KING_CROWN","name":"Crown","slot":"HAT","model":"geometry.king_crown","textureAsset":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","access":"FREE"},
              {"id":"OTHER","name":"Other","slot":"BACK","model":"geometry.other","textureAsset":"bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb","access":"FREE"}
            ]}
            """;
        CosmeticCatalog catalog = dev.cheesecosmetic.data.CatalogParser.parseCatalog(json);
        List<CosmeticSet.WornItem> outfit = LocalDev.demoOutfit(catalog);
        assertEquals(1, outfit.size());
        assertEquals("KING_CROWN", outfit.get(0).id);
        assertEquals("HAT", outfit.get(0).slot);
    }

    @Test
    void modelIdSafety() {
        assertTrue(dev.cheesecosmetic.client.ModelRepository.safeModelId("geometry.3d_glasses"));
        assertFalse(dev.cheesecosmetic.client.ModelRepository.safeModelId("../geometry"));
        assertFalse(dev.cheesecosmetic.client.ModelRepository.safeModelId("bad/id"));
        assertFalse(dev.cheesecosmetic.client.ModelRepository.safeModelId(""));
        assertEquals(0.02, ModelRepository.cosmeticInflate("HEAD"), 1e-9);
        assertEquals(0.04, ModelRepository.cosmeticInflate("FULL_BODY"), 1e-9);
        assertEquals(0.01, ModelRepository.cosmeticInflate("UNKNOWN_SLOT"), 1e-9);
    }
}
