package dev.cheesecosmetic.model;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class CapeTextureTest {
    @Test
    void matchesMannequinCapePreviews() {
        assertTrue(CapeTexture.isMannequinPreview("https://cdn.cheesestd.xyz/cosmetics/previews/EPOCH_LAVA_CAPE.png"));
        assertTrue(CapeTexture.isMannequinPreview("EPOCH_AURORA_CAPE.png?x=1"));
        assertFalse(CapeTexture.isMannequinPreview("https://cdn.cheesestd.xyz/cosmetics/previews/EPOCH_GOLD_DRAGON.png"));
        assertFalse(CapeTexture.isMannequinPreview(null));
    }

    @Test
    void derivesCapeTextureFromMannequinPreview() throws Exception {
        BufferedImage preview = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = preview.createGraphics();
        g.setColor(new Color(255, 0, 0, 0));
        g.fillRect(0, 0, 128, 128);
        g.setColor(new Color(30, 120, 220, 255));
        g.fillRect(48, 48, 32, 60);
        g.dispose();
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(preview, "png", png);

        byte[] derived = CapeTexture.deriveFromPreview(png.toByteArray());
        BufferedImage out = ImageIO.read(new ByteArrayInputStream(derived));
        assertNotNull(out);
        assertEquals(64, out.getWidth());
        assertEquals(32, out.getHeight());
        int front = out.getRGB(5, 8);
        assertEquals(255, (front >>> 24) & 0xFF);
        assertTrue(((front >> 16) & 0xFF) < 100);
        assertTrue(((front) & 0xFF) > 150);
        assertEquals(out.getRGB(1, 8), out.getRGB(0, 8));
        assertEquals(out.getRGB(10, 8), out.getRGB(11, 8));
    }

    @Test
    void rejectsInvalidPreview() {
        assertThrows(IOException.class, () -> CapeTexture.deriveFromPreview(new byte[]{1, 2, 3}));
    }
}
