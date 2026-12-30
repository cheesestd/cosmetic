package dev.cheesecosmetic.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.cheesecosmetic.Log;
import dev.cheesecosmetic.data.CatalogItem;
import dev.cheesecosmetic.model.Cover;
import dev.cheesecosmetic.model.Pixels;
import dev.cheesecosmetic.net.HttpTransport;
import dev.cheesecosmetic.net.SkinUrls;
import dev.cheesecosmetic.net.UserAgent;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

public final class SkinMaskService {
    private static final int CAPACITY = 64;
    private static final int LOOK_CAPACITY = 256;
    private static final int MAX_SKIN_BYTES = 1024 * 1024;
    private static final HttpClient HTTP = createHttp();

    private static HttpClient createHttp() {
        HttpClient.Builder builder = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER);
        ProxySelector proxy = HttpTransport.explicitProxy();
        if (proxy != null) builder.proxy(proxy);
        return builder.build();
    }

    public record Look(ResourceLocation maskedTexture, Set<String> coveredParts) {
        public static final Look NONE = new Look(null, Set.of());
    }

    private final CosmeticService service;
    private final Map<String, ResourceLocation> textures = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ResourceLocation> eldest) {
            if (size() > CAPACITY) {
                built.values().removeIf(look -> eldest.getValue().equals(look.maskedTexture()));
                release(eldest.getValue());
                return true;
            }
            return false;
        }
    };
    private final Map<String, Look> built = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Look> eldest) {
            return size() > LOOK_CAPACITY;
        }
    };
    private final Map<String, Pixels> skinPixels = new ConcurrentHashMap<>();
    private final Set<String> skinPending = ConcurrentHashMap.newKeySet();
    private final Set<String> skinFailed = ConcurrentHashMap.newKeySet();
    private final AtomicInteger generation = new AtomicInteger();

    public SkinMaskService(CosmeticService service) {
        this.service = service;
    }

    public Look resolve(AbstractClientPlayer player, List<CatalogItem> outfit, boolean slim, MaskRepository masks) {
        List<String> maskIds = Cover.maskAssetsForOutfit(outfit, slim);
        if (maskIds.isEmpty()) return Look.NONE;
        List<Pixels> pixels = new ArrayList<>(maskIds.size());
        for (String id : maskIds) {
            masks.ensure(id);
            Pixels mask = masks.get(id);
            if (mask == null) return Look.NONE;
            pixels.add(mask);
        }
        PlayerSkin skinInfo = player.getSkin();
        String key = player.getUUID() + "|" + skinInfo.texture() + "|" + slim + "|" + String.join(",", maskIds);
        Look cached = built.get(key);
        if (cached != null) return cached;

        Set<String> covered = Cover.coveredParts(pixels, slim);
        Pixels skin = skinPixels(skinInfo);
        if (skin == null) {
            if (!skinFailed.contains(skinKey(skinInfo))) return new Look(null, covered);
            Look look = new Look(null, covered);
            built.put(key, look);
            return look;
        }
        ResourceLocation masked = null;
        try {
            Pixels cut = skin.copy();
            if (Cover.cutSkin(cut, pixels, slim)) masked = textureFor(key, cut);
        } catch (Throwable t) {
            Log.warnOnce("skin-mask", "cheesecosmetic: cannot build masked skin ({})", t.getClass().getSimpleName());
        }
        Look look = new Look(masked, covered);
        built.put(key, look);
        return look;
    }

    private static String skinKey(PlayerSkin skin) {
        String url = skin.textureUrl();
        return skin.texture() + "|" + (url == null ? "" : url);
    }

    private Pixels skinPixels(PlayerSkin skin) {
        ResourceLocation location = skin.texture();
        Pixels ready = skinPixels.get(location.toString());
        if (ready != null) return ready;
        String key = skinKey(skin);
        if (skinFailed.contains(key)) return null;
        String url = skin.textureUrl();
        if (url == null || url.isBlank()) {
            Pixels local = readLocalSkin(key, location);
            return local;
        }
        if (!skinPending.add(key)) return null;
        final int gen = generation.get();
        service.submit(() -> {
            try {
                byte[] bytes = download(url);
                Pixels pixels = decodeSkin(bytes);
                if (pixels == null) throw new IOException("bad skin image");
                if (gen != generation.get()) return;
                skinPixels.put(location.toString(), pixels);
            } catch (Throwable t) {
                if (gen == generation.get()) {
                    skinFailed.add(key);
                    Log.warnOnce("skin-load-" + location, "cheesecosmetic: skin {} could not be loaded ({})",
                        location, t.getClass().getSimpleName());
                }
            } finally {
                skinPending.remove(key);
            }
        });
        return null;
    }

    private Pixels readLocalSkin(String key, ResourceLocation location) {
        try {
            var resource = Minecraft.getInstance().getResourceManager().getResource(location);
            if (resource.isEmpty()) {
                skinFailed.add(key);
                return null;
            }
            byte[] bytes;
            try (InputStream in = resource.get().open()) {
                bytes = readLimited(in, MAX_SKIN_BYTES);
            }
            Pixels pixels = decodeSkin(bytes);
            if (pixels == null) {
                skinFailed.add(key);
                return null;
            }
            skinPixels.put(location.toString(), pixels);
            return pixels;
        } catch (Throwable t) {
            skinFailed.add(key);
            return null;
        }
    }

    private static byte[] download(String raw) throws IOException, InterruptedException {
        URI uri = URI.create(SkinUrls.normalize(raw));
        HttpRequest request = HttpRequest.newBuilder(uri)
            .GET()
            .timeout(Duration.ofSeconds(15))
            .header("User-Agent", UserAgent.VALUE)
            .header("Accept", "image/png,image/*")
            .build();
        HttpResponse<InputStream> response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() != 200) throw new IOException("skin http " + response.statusCode());
        try (InputStream in = response.body()) {
            return readLimited(in, MAX_SKIN_BYTES);
        }
    }

    private static byte[] readLimited(InputStream in, int max) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = in.read(buffer)) != -1) {
            total += read;
            if (total > max) throw new IOException("skin too large");
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    static Pixels decodeSkin(byte[] bytes) throws IOException {
        NativeImage raw = NativeImage.read(bytes);
        NativeImage image = normalizeSkin(raw);
        if (image == null) return null;
        try (image) {
            int w = image.getWidth();
            int h = image.getHeight();
            int[] argb = new int[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) argb[y * w + x] = image.getPixelRGBA(x, y);
            }
            return Pixels.fromNative(argb, w, h);
        }
    }

    private static NativeImage normalizeSkin(NativeImage raw) {
        int w = raw.getWidth();
        int h = raw.getHeight();
        if (w == 64 && h == 32) {
            NativeImage out = new NativeImage(64, 64, true);
            out.copyFrom(raw);
            raw.close();
            out.fillRect(0, 32, 64, 32, 0);
            out.copyRect(4, 16, 16, 32, 4, 4, true, false);
            out.copyRect(8, 16, 16, 32, 4, 4, true, false);
            out.copyRect(0, 20, 24, 32, 4, 12, true, false);
            out.copyRect(4, 20, 16, 32, 4, 12, true, false);
            out.copyRect(8, 20, 8, 32, 4, 12, true, false);
            out.copyRect(12, 20, 16, 32, 4, 12, true, false);
            out.copyRect(44, 16, -8, 32, 4, 4, true, false);
            out.copyRect(48, 16, -8, 32, 4, 4, true, false);
            out.copyRect(40, 20, 0, 32, 4, 12, true, false);
            out.copyRect(44, 20, -8, 32, 4, 12, true, false);
            out.copyRect(48, 20, -16, 32, 4, 12, true, false);
            out.copyRect(52, 20, -8, 32, 4, 12, true, false);
            setNoAlpha(out, 0, 0, 32, 16);
            clearLegacyHat(out, 32, 0, 64, 32);
            setNoAlpha(out, 0, 16, 64, 32);
            setNoAlpha(out, 16, 48, 48, 64);
            return out;
        }
        if (w == 64 && h == 64) {
            setNoAlpha(raw, 0, 0, 32, 16);
            setNoAlpha(raw, 0, 16, 64, 32);
            setNoAlpha(raw, 16, 48, 48, 64);
            return raw;
        }
        if (w >= 64 && w == h && w <= 512 && w % 64 == 0) return raw;
        raw.close();
        return null;
    }

    private static void clearLegacyHat(NativeImage image, int x0, int y0, int x1, int y1) {
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) {
                if ((image.getPixelRGBA(x, y) >>> 24) < 128) return;
            }
        }
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) image.setPixelRGBA(x, y, image.getPixelRGBA(x, y) & 0xFFFFFF);
        }
    }

    private static void setNoAlpha(NativeImage image, int x0, int y0, int x1, int y1) {
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) image.setPixelRGBA(x, y, image.getPixelRGBA(x, y) | 0xFF000000);
        }
    }

    private ResourceLocation textureFor(String key, Pixels pixels) {
        NativeImage image = new NativeImage(pixels.width, pixels.height, false);
        for (int y = 0; y < pixels.height; y++) {
            for (int x = 0; x < pixels.width; x++) {
                image.setPixelRGBA(x, y, pixels.at(x, y));
            }
        }
        DynamicTexture texture = new DynamicTexture(image);
        String hash = dev.cheesecosmetic.net.Epa.sha256Hex(key.getBytes(StandardCharsets.UTF_8)).substring(0, 24);
        ResourceLocation location = ResourceLocation.fromNamespaceAndPath("cheesecosmetic", "skin/" + hash);
        Minecraft.getInstance().getTextureManager().register(location, texture);
        texture.setFilter(false, false);
        textures.put(key, location);
        return location;
    }

    private static void release(ResourceLocation location) {
        try {
            Minecraft.getInstance().getTextureManager().release(location);
        } catch (Throwable ignored) {
        }
    }

    public void releaseAll() {
        generation.incrementAndGet();
        for (ResourceLocation location : new ArrayList<>(textures.values())) release(location);
        textures.clear();
        built.clear();
        skinPixels.clear();
        skinPending.clear();
        skinFailed.clear();
    }
}
