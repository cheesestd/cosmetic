package dev.cheesecosmetic.model;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

public final class CapeTexture {
    private static final Pattern MANNEQUIN_CAPE =
        Pattern.compile("(?:^|/)[A-Z0-9]+_[A-Z0-9_]+_CAPE\\.png(?:\\?|$)", Pattern.CASE_INSENSITIVE);
    public static final int WIDTH = 64;
    public static final int HEIGHT = 32;

    private CapeTexture() {
    }

    public static boolean isMannequinPreview(String previewUrl) {
        return previewUrl != null && MANNEQUIN_CAPE.matcher(previewUrl).find();
    }

    public static byte[] deriveFromPreview(byte[] png) throws IOException {
        if (png == null || png.length == 0) throw new IOException("empty preview");
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        if (image == null) throw new IOException("preview is not an image");
        int width = image.getWidth();
        int height = image.getHeight();
        if (width <= 0 || height <= 0) throw new IOException("empty preview image");
        int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
        int x0 = width;
        int y0 = height;
        int x1 = -1;
        int y1 = -1;
        for (int y = 0; y < height; y++) {
            int row = y * width;
            for (int x = 0; x < width; x++) {
                if (((pixels[row + x] >>> 24) & 0xFF) > 20) {
                    if (x < x0) x0 = x;
                    if (x > x1) x1 = x;
                    if (y < y0) y0 = y;
                    if (y > y1) y1 = y;
                }
            }
        }
        if (x1 < x0 || y1 < y0) throw new IOException("preview has no visible pixels");
        int bw = x1 - x0 + 1;
        int bh = y1 - y0 + 1;
        int sy = y0 + (int) Math.round(bh * 0.258);
        int sh = y1 - sy + 1;
        if (sh < 4) throw new IOException("preview cape area is too small");

        BufferedImage out = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setComposite(AlphaComposite.Src);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            BufferedImage sub = image.getSubimage(x0, sy, bw, sh);
            g.drawImage(sub, 1, 1, 10, 16, null);
            g.drawImage(sub, 12, 1, 10, 16, null);
        } finally {
            g.dispose();
        }
        copy(out, 1, 1, 1, 16, 0, 1);
        copy(out, 10, 1, 1, 16, 11, 1);
        copy(out, 1, 1, 10, 1, 1, 0);
        copy(out, 12, 16, 10, 1, 11, 0);

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        if (!ImageIO.write(out, "png", bytes)) throw new IOException("cannot encode cape texture");
        return bytes.toByteArray();
    }

    private static void copy(BufferedImage image, int sx, int sy, int w, int h, int dx, int dy) {
        int[] pixels = image.getRGB(sx, sy, w, h, null, 0, w);
        image.setRGB(dx, dy, w, h, pixels, 0, w);
    }
}
