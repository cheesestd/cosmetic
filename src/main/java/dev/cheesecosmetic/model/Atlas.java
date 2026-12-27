package dev.cheesecosmetic.model;

public final class Atlas {
    public static final int FPS = 20;
    private static final double SLACK = 0.02;
    private static final int MOST = 512;

    private Atlas() {
    }

    private static int wholePixels(double value) {
        long rounded = Math.round(value);
        return rounded > 0 && Math.abs(value - rounded) < 0.001 ? (int) rounded : 0;
    }

    private static boolean sameScale(int imageWidth, double textureWidth, int imageHeight, double textureHeight) {
        int width = wholePixels(textureWidth);
        int height = wholePixels(textureHeight);
        if (width <= 0 || height <= 0 || imageWidth % width != 0 || imageHeight % height != 0) return false;
        int across = imageWidth / width;
        return across >= 2 && across == imageHeight / height;
    }

    public static int atlasFrames(int imageWidth, int imageHeight, double textureWidth, double textureHeight) {
        if (!(imageWidth > 0) || !(imageHeight > 0) || !(textureWidth > 0) || !(textureHeight > 0)) return 1;
        if (sameScale(imageWidth, textureWidth, imageHeight, textureHeight)) return 1;
        int whole = wholePixels(textureHeight);
        if (whole > 0 && imageHeight % whole == 0) {
            int count = imageHeight / whole;
            if (count >= 2 && count <= MOST) return count;
            if (count == 1) return 1;
        }
        double frameHeight = (imageWidth * textureHeight) / textureWidth;
        if (!(frameHeight > 0)) return 1;
        int count = (int) Math.round(imageHeight / frameHeight);
        if (count < 2 || count > MOST) return 1;
        if (Math.abs(imageHeight / (double) count - frameHeight) > SLACK * frameHeight) return 1;
        return count;
    }

    public static double atlasWidthShare(int imageWidth, double textureWidth) {
        if (!(imageWidth > 0) || !(textureWidth > 0)) return 1;
        double times = imageWidth / textureWidth;
        if (Math.abs(times - Math.round(times)) < 0.0001) return 1;
        double share = textureWidth / imageWidth;
        return share > 0 && share <= 1 ? share : 1;
    }
}
