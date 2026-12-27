package dev.cheesecosmetic.model;

import java.util.Arrays;

public final class Pixels {
    public final int width;
    public final int height;
    public final byte[] data;

    public Pixels(int width, int height, byte[] data) {
        this.width = width;
        this.height = height;
        this.data = data;
    }

    public static Pixels empty() {
        return new Pixels(0, 0, new byte[0]);
    }

    public boolean valid() {
        return width > 0 && height > 0 && data.length >= width * height * 4;
    }

    public int at(int x, int y) {
        int i = (y * width + x) * 4;
        return (data[i] & 0xFF) | ((data[i + 1] & 0xFF) << 8) | ((data[i + 2] & 0xFF) << 16) | ((data[i + 3] & 0xFF) << 24);
    }

    public static Pixels fromNative(int[] nativePixels, int width, int height) {
        Pixels out = new Pixels(width, height, new byte[width * height * 4]);
        for (int i = 0; i < width * height; i++) {
            int c = nativePixels[i];
            out.data[i * 4] = (byte) (c & 0xFF);
            out.data[i * 4 + 1] = (byte) ((c >> 8) & 0xFF);
            out.data[i * 4 + 2] = (byte) ((c >> 16) & 0xFF);
            out.data[i * 4 + 3] = (byte) ((c >>> 24) & 0xFF);
        }
        return out;
    }

    public Pixels copy() {
        return new Pixels(width, height, Arrays.copyOf(data, data.length));
    }
}
