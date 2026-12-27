package dev.cheesecosmetic;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ConfigTest {
    @Test
    void envOverridesConfigAndLocalModeDetection() {
        CheeseCosmeticConfig cfg = CheeseCosmeticConfig.parse(JsonParser.parseString("""
            {"enabled":true,"apiRoot":"https://config.example/v2","token":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","cosmeticCacheMinutes":15,
             "demoCosmetics":false,"demoEquippedFile":""}
            """).getAsJsonObject());
        assertEquals(15, cfg.cosmeticCacheMinutes);

        CheeseCosmeticConfig.Effective remote = CheeseCosmeticConfig.resolve(cfg, Map.of(
            "EPOCH_API_BASE", "https://env.example/v2",
            "EPOCH_COSMETICS_TOKEN", "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
        ));
        assertEquals("https://env.example/v2", remote.apiRoot);
        assertEquals("env", remote.tokenFrom);
        assertTrue(remote.token.startsWith("bbbb"));
        assertFalse(remote.localMode);

        CheeseCosmeticConfig.Effective fromConfig = CheeseCosmeticConfig.resolve(cfg, Map.of());
        assertEquals("config", fromConfig.tokenFrom);
        assertEquals("https://config.example/v2", fromConfig.apiRoot);

        CheeseCosmeticConfig.Effective aliases = CheeseCosmeticConfig.resolve(cfg, Map.of(
            "CHEESECOSMETIC_API_BASE", "https://alias.example/v2",
            "CHEESECOSMETIC_TOKEN", "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
            "CHEESECOSMETIC_DIR", "D:/cheese-assets"
        ));
        assertEquals("https://alias.example/v2", aliases.apiRoot);
        assertEquals("env", aliases.tokenFrom);
        assertTrue(aliases.localMode);
        assertEquals("D:/cheese-assets", aliases.localDir);

        CheeseCosmeticConfig.Effective epochWins = CheeseCosmeticConfig.resolve(cfg, Map.of(
            "EPOCH_API_BASE", "https://epoch.example/v2",
            "CHEESECOSMETIC_API_BASE", "https://alias.example/v2"
        ));
        assertEquals("https://alias.example/v2", epochWins.apiRoot);
    }

    @Test
    void invalidTokenFormatIsRejected() {
        assertTrue(CheeseCosmeticConfig.validToken("a".repeat(32)));
        assertTrue(CheeseCosmeticConfig.validToken("0123456789abcdefABCDEF0123456789"));
        assertFalse(CheeseCosmeticConfig.validToken("a".repeat(31)));
        assertFalse(CheeseCosmeticConfig.validToken("g".repeat(64)));
        assertFalse(CheeseCosmeticConfig.validToken("a".repeat(257)));
        assertFalse(CheeseCosmeticConfig.validToken(null));
    }

    @Test
    void localModeFromDemoOrEnvironment() {
        CheeseCosmeticConfig cfg = CheeseCosmeticConfig.parse(JsonParser.parseString("""
            {"demoCosmetics":true,"demoEquippedFile":"my-equipped.json"}
            """).getAsJsonObject());
        assertTrue(cfg.demoCosmetics);
        assertEquals("my-equipped.json", cfg.demoEquippedFile);
        CheeseCosmeticConfig.Effective eff = CheeseCosmeticConfig.resolve(cfg, Map.of("EPOCH_COSMETICS_DIR", "D:/tools/cosmetics"));
        assertTrue(eff.localMode);
        assertEquals("D:/tools/cosmetics", eff.localDir);
        assertTrue(eff.enabled);

        CheeseCosmeticConfig disabled = CheeseCosmeticConfig.parse(JsonParser.parseString("{\"enabled\":false}").getAsJsonObject());
        assertFalse(CheeseCosmeticConfig.resolve(disabled, Map.of()).enabled);

        CheeseCosmeticConfig demoPath = CheeseCosmeticConfig.parse(JsonParser.parseString("{\"demoCosmetics\":\"D:/cosmetic-source/assets/epoch\"}").getAsJsonObject());
        assertTrue(demoPath.demoCosmetics);
        assertEquals("D:/cosmetic-source/assets/epoch", demoPath.demoDir);

        CheeseCosmeticConfig defaults = CheeseCosmeticConfig.defaults();
        assertEquals("https://api.cheesestd.xyz/v2", defaults.apiRoot);
        assertEquals(60, defaults.cosmeticCacheMinutes);
    }
}
