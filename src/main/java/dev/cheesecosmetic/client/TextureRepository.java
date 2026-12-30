package dev.cheesecosmetic.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.cheesecosmetic.Log;
import dev.cheesecosmetic.model.CapeTexture;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

public final class TextureRepository {
    private static final int MAX_UPLOADED = 128;
    private static final int MAX_PREVIEW_BYTES = 2 * 1024 * 1024;

    public static final class RenderTex {
        public final ResourceLocation location;
        public final int width;
        public final int height;
        public final String assetId;

        RenderTex(String assetId, ResourceLocation location, int width, int height) {
            this.assetId = assetId;
            this.location = location;
            this.width = width;
            this.height = height;
        }
    }

    private final CosmeticService service;
    private final Map<String, NativeImage> prepared = new ConcurrentHashMap<>();
    private final Set<String> pending = ConcurrentHashMap.newKeySet();
    private final Set<String> failed = ConcurrentHashMap.newKeySet();
    private final java.util.concurrent.atomic.AtomicInteger generation = new java.util.concurrent.atomic.AtomicInteger();

    private final LinkedHashMap<String, RenderTex> uploaded = new LinkedHashMap<>(64, 0.75f, true);

    public TextureRepository(CosmeticService service) {
        this.service = service;
    }

    public void ensure(String assetId) {
        if (assetId == null || assetId.isEmpty()) return;
        if (failed.contains(assetId) || prepared.containsKey(assetId) || uploaded.containsKey(assetId)) return;
        if (!pending.add(assetId)) return;
        final int gen = generation.get();
        service.submit(() -> {
            try {
                byte[] bytes = service.assets().load(assetId);
                NativeImage image = NativeImage.read(bytes);
                if (image.getWidth() <= 0 || image.getHeight() <= 0 || image.getWidth() > 4096 || image.getHeight() > 4096) {
                    image.close();
                    throw new IllegalArgumentException("unsupported texture size");
                }
                if (gen != generation.get()) {
                    image.close();
                    return;
                }
                prepared.put(assetId, image);
            } catch (Throwable t) {
                if (gen == generation.get()) {
                    failed.add(assetId);
                    Log.warnOnce("texture-" + assetId, "cheesecosmetic: texture {} could not be loaded ({})", AssetLoader.shortId(assetId), t.getClass().getSimpleName());
                }
            } finally {
                pending.remove(assetId);
            }
        });
    }

    public void ensurePreview(String key, String previewUrl) {
        if (key == null || key.isEmpty() || previewUrl == null || previewUrl.isEmpty()) return;
        if (failed.contains(key) || prepared.containsKey(key) || uploaded.containsKey(key)) return;
        if (service.api() == null || service.localMode()) return;
        if (!pending.add(key)) return;
        final int gen = generation.get();
        service.submit(() -> {
            try {
                byte[] preview = service.api().fetchPreview(previewUrl);
                byte[] derived = CapeTexture.deriveFromPreview(preview);
                NativeImage image = NativeImage.read(derived);
                if (image.getWidth() <= 0 || image.getHeight() <= 0 || image.getWidth() > 4096 || image.getHeight() > 4096) {
                    image.close();
                    throw new IllegalArgumentException("unsupported cape texture size");
                }
                if (gen != generation.get()) {
                    image.close();
                    return;
                }
                prepared.put(key, image);
            } catch (Throwable t) {
                if (gen == generation.get()) {
                    failed.add(key);
                    Log.warnOnce("cape-preview-" + key, "cheesecosmetic: cape preview texture could not be loaded ({})", t.getClass().getSimpleName());
                }
            } finally {
                pending.remove(key);
            }
        });
    }

    public RenderTex get(String assetId) {
        if (assetId == null) return null;
        RenderTex hit = uploaded.get(assetId);
        if (hit != null) return hit;
        if (!RenderSystem.isOnRenderThread()) return null;
        NativeImage image = prepared.remove(assetId);
        if (image == null) {

            return null;
        }
        try {
            DynamicTexture texture = new DynamicTexture(image);
            ResourceLocation location = ResourceLocation.fromNamespaceAndPath("cheesecosmetic",
                "cosmetic/" + dev.cheesecosmetic.net.Epa.sha256Hex(assetId.getBytes(StandardCharsets.UTF_8)).substring(0, 24));
            Minecraft.getInstance().getTextureManager().register(location, texture);
            texture.setFilter(false, false);
            RenderTex renderTex = new RenderTex(assetId, location, image.getWidth(), image.getHeight());
            uploaded.put(assetId, renderTex);
            trimUploaded();
            return renderTex;
        } catch (Throwable t) {
            try {
                image.close();
            } catch (Throwable ignored) {
            }
            failed.add(assetId);
            Log.warnOnce("texture-upload-" + assetId, "cheesecosmetic: texture {} upload failed ({})", AssetLoader.shortId(assetId), t.getClass().getSimpleName());
            return null;
        }
    }

    private void trimUploaded() {
        if (uploaded.size() <= MAX_UPLOADED) return;
        Minecraft mc = Minecraft.getInstance();
        Iterator<Map.Entry<String, RenderTex>> it = uploaded.entrySet().iterator();
        while (uploaded.size() > MAX_UPLOADED && it.hasNext()) {
            RenderTex old = it.next().getValue();
            it.remove();
            try {
                mc.getTextureManager().release(old.location);
            } catch (Throwable ignored) {
            }
        }
    }

    public void releaseAll() {
        generation.incrementAndGet();
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getTextureManager() != null) {
            for (RenderTex tex : new ArrayList<>(uploaded.values())) {
                try {
                    mc.getTextureManager().release(tex.location);
                } catch (Throwable ignored) {
                }
            }
        }
        uploaded.clear();
        for (NativeImage image : new ArrayList<>(prepared.values())) {
            try {
                image.close();
            } catch (Throwable ignored) {
            }
        }
        prepared.clear();
        pending.clear();
        failed.clear();
    }
}
