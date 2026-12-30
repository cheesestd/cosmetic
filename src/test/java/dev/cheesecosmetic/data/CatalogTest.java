package dev.cheesecosmetic.data;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CatalogTest {
    private static final String CATALOG = """
        {"items":[
          {"id":"DEMON_ONESIE","name":"Demon onesie","slot":"FULL_BODY","rarity":"EPIC","model":"geometry.demon_onesie",
           "animation":"animation.demon_onesie.idle","modelAsset":"0123456789abcdef0123456789abcdef",
           "textureAsset":"11111111111111111111111111111111","glowAsset":"22222222222222222222222222222222",
           "maskAssets":{"steve":"33333333333333333333333333333333","alex":"44444444444444444444444444444444"},
           "hides":{"TOP":[ "body" ],"HAT":{"hat":true,"hide":false}},
           "hidesArmor":["ARMS","CHEST","HEAD","LEGS"],"hidesHelmet":true,"side":"LEFT","tags":["featured"],
           "variants":[
             {"name":"black","title":"Black","color":"000000","textureAsset":"55555555555555555555555555555555","emissiveAsset":"66666666666666666666666666666666","preview":"https://cdn.example/p.png","rarity":"EPIC","price":500,"code":"DEMON_ONESIE~black"},
             {"name":"white","title":"White","color":"FFFFFF","textureAsset":"77777777777777777777777777777777"}
           ]},
          {"id":"DEV_ITEM","name":"Dev","slot":"HAT","model":"geometry.dev","textureAsset":"88888888888888888888888888888888","development":true,"access":"STAFF","staffOnly":true},
          {"id":"EPOCH_LAVA_CAPE","name":"Lava","slot":"CAPE","model":"geometry.bundled_epoch_lava_cape","preview":"https://cdn.cheesestd.xyz/cosmetics/previews/EPOCH_LAVA_CAPE.png"},
          {"id":"ORPHAN","name":"No texture","slot":"BACK","model":"geometry.orphan"}
        ]}
        """;

    @Test
    void parsesCatalogFields() {
        CosmeticCatalog catalog = CatalogParser.parseCatalog(CATALOG);
        assertEquals(4, catalog.items().size());
        assertEquals("https://cdn.cheesestd.xyz/cosmetics/previews/EPOCH_LAVA_CAPE.png",
            catalog.find("EPOCH_LAVA_CAPE").preview);
        CatalogItem item = catalog.find("DEMON_ONESIE");
        assertNotNull(item);
        assertEquals("FULL_BODY", item.slot);
        assertEquals("EPIC", item.rarity);
        assertEquals("geometry.demon_onesie", item.model);
        assertEquals("animation.demon_onesie.idle", item.animation);
        assertEquals("0123456789abcdef0123456789abcdef", item.modelAsset);
        assertEquals("11111111111111111111111111111111", item.textureAsset);
        assertEquals("22222222222222222222222222222222", item.glowAsset);
        assertEquals("33333333333333333333333333333333", item.maskAssets.get("steve"));
        assertEquals("44444444444444444444444444444444", item.maskAssets.get("alex"));
        assertEquals(Map.of("TOP", List.of("body"), "HAT", List.of("hat")), item.hides);
        assertTrue(item.hidesHelmet);
        assertTrue(item.hidesArmorSlot("head"));
        assertTrue(item.hidesArmorSlot("CHEST"));
        assertFalse(item.hidesArmorSlot("FEET"));
        assertFalse(item.hidesAllArmor);
        assertEquals("LEFT", item.side);
        assertEquals(List.of("featured"), item.tags);
        assertEquals(2, item.variants.size());
        CatalogItem.Variant black = item.variants.get(0);
        assertEquals("black", black.name);
        assertEquals("Black", black.title);
        assertEquals("55555555555555555555555555555555", black.textureAsset);
        assertEquals("66666666666666666666666666666666", black.glowAsset);
        assertEquals(500.0, black.price);
        assertEquals("DEMON_ONESIE~black", black.code);

        assertSame(item, catalog.find("demon_onesie"));

        assertTrue(catalog.find("DEV_ITEM").development);
        assertTrue(catalog.find("DEV_ITEM").staffOnly);
        assertNull(catalog.find("UNKNOWN"));
    }

    @Test
    void picksVariantOrDefault() {
        CosmeticCatalog catalog = CatalogParser.parseCatalog(CATALOG);
        CatalogItem item = catalog.find("DEMON_ONESIE");
        assertEquals("white", item.pickVariant(null).name, "white is the preferred default variant");
        assertEquals("black", item.pickVariant("BLACK").name, "worn variant wins (case-insensitive)");
        assertEquals("white", item.pickVariant("missing").name, "unknown variant falls back to default");
        assertNull(catalog.find("ORPHAN").pickVariant("x"));
    }

    @Test
    void parsesHidesArmorBooleanAndMissingFields() {
        CatalogItem item = CatalogParser.parseItem(JsonParser.parseString("""
            {"id":"X","slot":"HAT","model":"m","hidesArmor":true,"hidesHelmet":false}
            """).getAsJsonObject());
        assertNotNull(item);
        assertTrue(item.hidesArmorSlot("anything"));
        assertFalse(item.hidesHelmet);
        assertEquals("X", item.name);
        assertTrue(item.variants.isEmpty());
        assertNull(CatalogParser.parseItem(JsonParser.parseString("{\"id\":\"\"}").getAsJsonObject()));
    }

    @Test
    void parsesEquippedAndNormalisesUuids() {
        String json = """
            {"players":{
              "11111111-2222-3333-4444-555555555555":[{"id":"DEMON_ONESIE","slot":"FULL_BODY","variant":"black"},{"id":"HAT_X","slot":"HAT","variant":null}],
              "AAAAAAAA-BBBB-CCCC-DDDD-EEEEEEEEEEEE":[{"id":"X","slot":"HAT"},{"id":"X","slot":"HAT","variant":"y"}],
              "not-a-uuid":[{"id":"Y","slot":"HAT"}]
            }}
            """;
        Map<String, CosmeticSet> sets = CatalogParser.parseEquipped(JsonParser.parseString(json), 123L);
        assertEquals(2, sets.size());
        CosmeticSet self = sets.get("11111111-2222-3333-4444-555555555555");
        assertNotNull(self);
        assertEquals(2, self.items.size());
        assertEquals("black", self.items.get(0).variant);
        assertEquals(123L, self.receivedAt);
        CosmeticSet other = sets.get("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
        assertEquals(1, other.items.size(), "same slot replaces the previous item");
        assertEquals("y", other.items.get(0).variant);
    }

    @Test
    void cosmeticSetLimitsItemsAndDropsInvalid() {
        List<CosmeticSet.WornItem> many = new java.util.ArrayList<>();
        for (int i = 0; i < 80; i++) many.add(new CosmeticSet.WornItem("ITEM_" + i, "SLOT_" + i, null));
        many.add(new CosmeticSet.WornItem("", "BROKEN", null));
        CosmeticSet set = CosmeticSet.of(many, 1L);
        assertEquals(CosmeticSet.MAX_ITEMS, set.items.size());
        assertEquals("ITEM_79", set.items.get(set.items.size() - 1).id);
    }
}
