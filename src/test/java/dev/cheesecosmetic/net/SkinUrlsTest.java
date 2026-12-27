package dev.cheesecosmetic.net;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class SkinUrlsTest {
    @Test
    void allowsOnlyPublicHttpsSkinUrls() {
        assertTrue(SkinUrls.allowed("https://textures.minecraft.net/texture/abc"));
        assertTrue(SkinUrls.allowed("https://api.cheesestd.xyz/v2/users/Steve/skin/abc.png"));
        assertFalse(SkinUrls.allowed("http://textures.minecraft.net/texture/abc"));
        assertFalse(SkinUrls.allowed("https://127.0.0.1/skin.png"));
        assertFalse(SkinUrls.allowed("https://192.168.1.10/skin.png"));
        assertFalse(SkinUrls.allowed("https://[fd00::1]/skin.png"));
        assertFalse(SkinUrls.allowed("https://0.0.0.0/skin.png"));
        assertFalse(SkinUrls.allowed("https://printer.local/skin.png"));
        assertFalse(SkinUrls.allowed("https://user:pass@textures.minecraft.net/texture/abc"));
        assertFalse(SkinUrls.allowed("https://textures.minecraft.net:8443/texture/abc"));
        assertFalse(SkinUrls.allowed("file:///etc/passwd"));
        assertFalse(SkinUrls.allowed("not a url"));
        assertFalse(SkinUrls.allowed(null));
    }

    @Test
    void upgradesKnownMojangTextureHost() throws Exception {
        assertEquals("https://textures.minecraft.net/texture/abc",
            SkinUrls.normalize("http://textures.minecraft.net/texture/abc"));
        assertThrows(IOException.class, () -> SkinUrls.normalize("http://example.com/skin.png"));
    }
}
