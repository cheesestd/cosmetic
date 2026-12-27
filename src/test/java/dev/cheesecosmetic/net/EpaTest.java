package dev.cheesecosmetic.net;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

class EpaTest {

    private static final String TOKEN = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private static final String ASSET_ID = "0123456789abcdef0123456789abcdef";
    private static final String WRAP_SALT = "epoch-cosmetics-v1";
    private static final String WRAP_INFO = "11111111-2222-3333-4444-555555555555|" + ASSET_ID;
    private static final String WRAP_NONCE = "a1a2a3a4a5a6a7a8a9aaabac";
    private static final String WRAPPED_KEY = "NYUHUNEx+FBNVELtz/VedjzlW5wqksIC0+LnAn3wId+ScVJhup7IQ0FTyzI7gEXA";
    private static final String CONTAINER = "RVBDQQEAAgOxsrO0tba3uLm6u7xus4LuHr0LsuLHedTqPwPNAteVaom1GVcruVfxTaUhyZT0UA==";
    private static final String PLAIN = "ZXBjYS10ZXN0LXZlY3Rvci00Mg==";
    private static final String SHA256 = "2058031a307b48a9ca747d13e226ce162ce82dc77df6de1afaa09e60e21c974d";
    private static final String SESSION_KEY = "6588c1d19c5868b49c5688b275fbb706772a81ef551cba35aa400e969638a816";

    private static Envelope envelope() {
        return new Envelope(ASSET_ID, "texture", "https://cdn.cheesestd.xyz/cosmetics/assets/x.epca", SHA256,
            18, "image/png", "AES-256-GCM", "HKDF-SHA256", WRAP_SALT, WRAP_INFO, WRAP_NONCE, WRAPPED_KEY, 1);
    }

    @Test
    void opensKnownVector() throws Exception {
        byte[] session = Epa.sessionKey(TOKEN.getBytes(StandardCharsets.UTF_8), WRAP_SALT, WRAP_INFO);
        assertEquals(SESSION_KEY, HexFormat.of().formatHex(session));
        byte[] opened = Epa.decryptAsset(TOKEN.getBytes(StandardCharsets.UTF_8), ASSET_ID, envelope(), Base64.getDecoder().decode(CONTAINER));
        assertArrayEquals(Base64.getDecoder().decode(PLAIN), opened);
        assertEquals(SHA256, Epa.sha256Hex(opened));
    }

    @Test
    void rejectsWrongTokenOrAssetId() {
        byte[] wrongToken = "1".repeat(64).getBytes(StandardCharsets.UTF_8);
        assertThrows(Epa.EpaException.class, () -> Epa.decryptAsset(wrongToken, ASSET_ID, envelope(), Base64.getDecoder().decode(CONTAINER)));
        assertThrows(Epa.EpaException.class, () -> Epa.decryptAsset(TOKEN.getBytes(StandardCharsets.UTF_8), "ffffffffffffffffffffffffffffffff",
            envelope(), Base64.getDecoder().decode(CONTAINER)));
    }

    @Test
    void rejectsTamperedContainer() {
        byte[] container = Base64.getDecoder().decode(CONTAINER);
        container[container.length - 1] ^= 0x01;
        assertThrows(Epa.EpaException.class, () -> Epa.decryptAsset(TOKEN.getBytes(StandardCharsets.UTF_8), ASSET_ID, envelope(), container));
    }

    @Test
    void rejectsWrongChecksum() {
        Envelope bad = new Envelope(ASSET_ID, "texture", "https://example.invalid/x", "0".repeat(64), 18, "image/png",
            "AES-256-GCM", "HKDF-SHA256", WRAP_SALT, WRAP_INFO, WRAP_NONCE, WRAPPED_KEY, 1);
        assertThrows(Epa.EpaException.class, () -> Epa.decryptAsset(TOKEN.getBytes(StandardCharsets.UTF_8), ASSET_ID, bad, Base64.getDecoder().decode(CONTAINER)));
    }

    @Test
    void rejectsUnknownContainer() {
        byte[] bad = Base64.getDecoder().decode(CONTAINER);
        bad[0] = 'X';
        assertThrows(Epa.EpaException.class, () -> Epa.decryptAsset(TOKEN.getBytes(StandardCharsets.UTF_8), ASSET_ID, envelope(), bad));
        assertThrows(Epa.EpaException.class, () -> Epa.decryptAsset(TOKEN.getBytes(StandardCharsets.UTF_8), ASSET_ID, envelope(), new byte[10]));
    }

    @Test
    void validatesAssetIds() {
        assertTrue(Epa.validAssetId(ASSET_ID));
        assertTrue(Epa.validAssetId("ABCDEF0123456789ABCDEF0123456789"));
        assertFalse(Epa.validAssetId("short"));
        assertFalse(Epa.validAssetId("zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz"));
        assertFalse(Epa.validAssetId(null));
    }
}
