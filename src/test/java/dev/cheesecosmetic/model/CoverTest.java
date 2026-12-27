package dev.cheesecosmetic.model;

import static org.junit.jupiter.api.Assertions.*;

import dev.cheesecosmetic.data.CatalogItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CoverTest {
    private static CatalogItem item(String id, String slot, Map<String, List<String>> hides, Map<String, String> masks) {
        return new CatalogItem(id, id, slot, null, null, null, null, null, null, null, null, null, null,
            masks, hides, List.of(), List.of(), false, false, false, Set.of(), false);
    }

    private static Pixels solid(int w, int h, int r, int g, int b, int a) {
        byte[] data = new byte[w * h * 4];
        for (int i = 0; i < w * h; i++) {
            data[i * 4] = (byte) r;
            data[i * 4 + 1] = (byte) g;
            data[i * 4 + 2] = (byte) b;
            data[i * 4 + 3] = (byte) a;
        }
        return new Pixels(w, h, data);
    }

    private static Pixels maskCovering(int x0, int y0, int x1, int y1) {
        Pixels mask = new Pixels(64, 64, new byte[64 * 64 * 4]);
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int at = (y * 64 + x) * 4;
                mask.data[at + 3] = (byte) 255;
            }
        }
        return mask;
    }

    @Test
    void hiddenBonesUseOtherItemsHidesMap() {
        CatalogItem a = item("A", "HAT", Map.of("B", List.of("outer", "Extra")), Map.of());
        CatalogItem b = item("B", "FACE", Map.of(), Map.of());
        CatalogItem c = item("C", "BACK", Map.of(), Map.of());
        assertEquals(Set.of("outer", "extra"), lower(Cover.hiddenBones(List.of(a, b, c), b)));
        assertTrue(Cover.hiddenBones(List.of(a, b, c), a).isEmpty());
        assertTrue(Cover.hiddenBones(List.of(a, b, c), c).isEmpty());

        CatalogItem aBase = new CatalogItem("A2", "A2", "HAT", null, null, null, null, null, null, null, "A", null, null,
            Map.of(), Map.of("A2", List.of("hand")), List.of(), List.of(), false, false, false, Set.of(), false);
        assertTrue(Cover.hiddenBones(List.of(a, aBase), a).isEmpty());
    }

    private static Set<String> lower(Set<String> in) {
        Set<String> out = new java.util.HashSet<>();
        for (String s : in) out.add(s.toLowerCase());
        return out;
    }

    @Test
    void picksMaskByModelAndSide() {
        Map<String, String> masks = Map.of(
            "steve", "m-steve",
            "alex", "m-alex",
            "alex.left", "m-alex-left",
            "steve.right", "m-steve-right"
        );
        CatalogItem it = item("X", "FACE", Map.of(), masks);
        assertEquals("m-steve", Cover.maskAsset(it, false, null));
        assertEquals("m-alex", Cover.maskAsset(it, true, null));
        assertEquals("m-alex-left", Cover.maskAsset(it, true, "LEFT"));
        assertEquals("m-steve", Cover.maskAsset(it, false, "left"));

        CatalogItem onlyRight = item("Y", "FACE", Map.of(), Map.of("steve.right", "r"));
        assertEquals("r", Cover.maskAsset(onlyRight, false, null));
        assertNull(Cover.maskAsset(item("Z", "FACE", Map.of(), Map.of()), false, null));
        assertEquals(List.of("a", "b"), Cover.maskAssetsForOutfit(List.of(
            item("1", "HAT", Map.of(), Map.of("steve", "b")),
            item("2", "EMOTE", Map.of(), Map.of("steve", "c")),
            item("3", "BACK", Map.of(), Map.of("steve", "a"))
        ), false));
    }

    @Test
    void cutsCoveredSkinPixelsAndFullParts() {
        Pixels skin = solid(64, 64, 255, 255, 255, 255);
        Pixels small = maskCovering(8, 8, 16, 16);
        assertTrue(Cover.maskHidesAnything(small));
        assertFalse(Cover.coveredParts(small, false).contains("HEAD"));
        assertTrue(Cover.cutSkin(skin, List.of(small), false));
        assertEquals(0, skin.data[(8 * 64 + 8) * 4 + 3], "covered pixel becomes transparent");
        assertEquals((byte) 255, skin.data[(0 * 64 + 0) * 4 + 3], "untouched pixel stays");
        assertEquals((byte) 255, skin.data[(40 * 64 + 40) * 4 + 3], "hat region stays");

        Pixels full = maskCovering(0, 0, 64, 64);
        Set<String> parts = Cover.coveredParts(full, false);
        assertTrue(parts.containsAll(Set.of("HEAD", "HAT", "BODY", "JACKET", "RIGHT_ARM", "RIGHT_SLEEVE", "LEFT_ARM", "LEFT_SLEEVE", "RIGHT_LEG", "RIGHT_PANTS", "LEFT_LEG", "LEFT_PANTS")));
        Pixels skin2 = solid(64, 64, 255, 255, 255, 255);
        assertTrue(Cover.cutSkin(skin2, List.of(full), false));
        assertEquals((byte) 0, skin2.data[(0 * 64 + 0) * 4 + 3]);
        assertEquals((byte) 0, skin2.data[(20 * 64 + 20) * 4 + 3]);

        Pixels empty = new Pixels(64, 64, new byte[64 * 64 * 4]);
        assertFalse(Cover.maskHidesAnything(empty));
        Pixels skin3 = solid(64, 64, 255, 255, 255, 255);
        assertFalse(Cover.cutSkin(skin3, List.of(empty), false));
        assertEquals((byte) 255, skin3.data[3]);
    }

    @Test
    void fullHeadMaskAddsHatLayer() {
        Pixels mask = maskCovering(8, 0, 24, 8);

        for (int y = 8; y < 16; y++) {
            for (int x = 0; x < 32; x++) {
                int at = (y * 64 + x) * 4;
                mask.data[at + 3] = (byte) 255;
            }
        }
        Set<String> parts = Cover.coveredParts(mask, false);
        assertTrue(parts.contains("HEAD"));
        assertTrue(parts.contains("HAT"));
        assertFalse(parts.contains("BODY"));
    }

    @Test
    void hidesRegularCapeOnlyForCapeSlot() {
        List<CatalogItem> outfit = new ArrayList<>();
        outfit.add(item("A", "WINGS", Map.of(), Map.of()));
        assertFalse(Cover.hidesRegularCape(outfit));
        outfit.add(item("B", "CAPE", Map.of(), Map.of()));
        assertTrue(Cover.hidesRegularCape(outfit));
    }
}
