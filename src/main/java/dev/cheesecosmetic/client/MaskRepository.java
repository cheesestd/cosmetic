package dev.cheesecosmetic.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.cheesecosmetic.Log;
import dev.cheesecosmetic.model.Pixels;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class MaskRepository {
    private static final int CAPACITY = 64;

    private final CosmeticService service;
    private final Map<String, Pixels> ready = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Pixels> eldest) {
            return size() > CAPACITY;
        }
    };
    private final Set<String> pending = ConcurrentHashMap.newKeySet();
    private final Set<String> failed = ConcurrentHashMap.newKeySet();
    private final AtomicInteger generation = new AtomicInteger();

    public MaskRepository(CosmeticService service) {
        this.service = service;
    }

    public void ensure(String assetId) {
        if (assetId == null || assetId.isEmpty()) return;
        synchronized (this) {
            if (ready.containsKey(assetId)) return;
        }
        if (failed.contains(assetId)) return;
        if (!pending.add(assetId)) return;
        final int gen = generation.get();
        service.submit(() -> {
            try {
                byte[] bytes = service.assets().load(assetId);
                Pixels pixels;
                try (NativeImage image = NativeImage.read(bytes)) {
                    int w = image.getWidth();
                    int h = image.getHeight();
                    if (w <= 0 || h <= 0 || w > 1024 || h > 1024) throw new IllegalArgumentException("bad mask size");
                    int[] argb = new int[w * h];
                    for (int y = 0; y < h; y++) {
                        for (int x = 0; x < w; x++) {
                            argb[y * w + x] = image.getPixelRGBA(x, y);
                        }
                    }
                    pixels = Pixels.fromNative(argb, w, h);
                }
                if (gen != generation.get()) return;
                synchronized (this) {
                    ready.put(assetId, pixels);
                }
            } catch (Throwable t) {
                if (gen == generation.get()) {
                    failed.add(assetId);
                    Log.warnOnce("mask-" + assetId, "cheesecosmetic: mask {} could not be loaded ({})", AssetLoader.shortId(assetId), t.getClass().getSimpleName());
                }
            } finally {
                pending.remove(assetId);
            }
        });
    }

    public synchronized Pixels get(String assetId) {
        return assetId == null ? null : ready.get(assetId);
    }

    public synchronized void releaseAll() {
        generation.incrementAndGet();
        ready.clear();
        pending.clear();
        failed.clear();
    }
}
