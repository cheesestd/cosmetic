package dev.cheesecosmetic.data;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class EffectParserTest {
    @Test
    void readsEquippedStylesFromShelves() {
        String json = """
            {"shelves":[
              {"kind":"kill_effect","equipped":"FX_KILL_EPOCHPILLAR","items":[
                {"code":"FX_KILL_LIGHTNING","style":"lightning","equipped":false},
                {"code":"FX_KILL_EPOCHPILLAR","style":"epochPillar","equipped":true}
              ]},
              {"kind":"aura","equipped":"FX_AURA_WINGS","items":[
                {"code":"FX_AURA_WINGS","style":"wings","equipped":true}
              ]},
              {"kind":"jump_circle","equipped":null,"items":[
                {"code":"FX_JUMP_RUNES","style":"runes","equipped":false}
              ]}
            ]}
            """;
        Map<String, String> styles = EffectParser.parseStyles(json);
        assertEquals("epochPillar", styles.get("kill_effect"));
        assertEquals("wings", styles.get("aura"));
        assertFalse(styles.containsKey("jump_circle"));
        assertEquals(2, styles.size());
    }

    @Test
    void returnsEmptyWhenNothingEquipped() {
        assertTrue(EffectParser.parseStyles("{\"shelves\":[]}").isEmpty());
        assertTrue(EffectParser.parseStyles("not json").isEmpty());
    }
}
