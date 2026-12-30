package dev.cheesecosmetic.client;

import dev.cheesecosmetic.Log;
import dev.cheesecosmetic.CheeseCosmeticConfig;
import dev.cheesecosmetic.data.CatalogItem;
import dev.cheesecosmetic.data.CosmeticCatalog;
import dev.cheesecosmetic.data.CosmeticSet;
import dev.cheesecosmetic.model.Cover;
import dev.cheesecosmetic.render.CosmeticPainter;
import dev.cheesecosmetic.render.RenderHides;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;

public final class CosmeticClient {
    public record OutfitItem(CatalogItem item, CosmeticSet.WornItem worn) {
    }

    private static volatile CosmeticService service;
    private static volatile TextureRepository textures;
    private static volatile MaskRepository masks;
    private static volatile ModelRepository models;
    private static volatile SkinMaskService skins;
    private static volatile boolean initialized;
    private static UUID lastPlayer;
    private static ResourceKey<net.minecraft.world.level.Level> lastDimension;

    private CosmeticClient() {
    }

    public static CosmeticService service() {
        return service;
    }

    public static TextureRepository textures() {
        return textures;
    }

    public static MaskRepository masks() {
        return masks;
    }

    public static ModelRepository models() {
        return models;
    }

    public static SkinMaskService skins() {
        return skins;
    }

    public static synchronized void init() {
        if (initialized) return;
        initialized = true;
        Path gameDir = FMLPaths.GAMEDIR.get();
        Path configDir = FMLPaths.CONFIGDIR.get();
        CheeseCosmeticConfig cfg = CheeseCosmeticConfig.load(configDir.resolve(CheeseCosmeticConfig.CONFIG_FILE));
        Map<String, String> env = System.getenv();
        CheeseCosmeticConfig.Effective eff = CheeseCosmeticConfig.resolve(cfg, env);
        boolean dev = !FMLEnvironment.production;
        String lang = "en";
        try {
            String selected = Minecraft.getInstance().getLanguageManager().getSelected();
            if (selected != null && !selected.isEmpty()) lang = selected.split("_")[0];
        } catch (Throwable ignored) {
        }

        CosmeticService.State state;
        if (!eff.enabled) {
            state = CosmeticService.State.DISABLED;
            Log.info("cheesecosmetic: disabled in config/cheesecosmetic.json");
        } else if (eff.localMode) {
            state = CosmeticService.State.ACTIVE;
        } else if (eff.token.isEmpty()) {
            state = CosmeticService.State.DISABLED;
            Log.warnOnce("no-token", "cheesecosmetic: cosmetics disabled for this session (EPOCH_COSMETICS_TOKEN is not set)");
        } else if (!CheeseCosmeticConfig.validToken(eff.token)) {
            state = CosmeticService.State.DISABLED;
            Log.warnOnce("bad-token", "cheesecosmetic: cosmetics disabled for this session (cosmetics token has invalid format)");
        } else {
            state = CosmeticService.State.ACTIVE;
        }

        CosmeticService.Params params = new CosmeticService.Params();
        params.configDir = configDir;
        params.gameDir = gameDir;
        params.apiRoot = eff.apiRoot;
        params.token = eff.token;
        params.localMode = eff.localMode || state == CosmeticService.State.DISABLED && eff.localMode;
        params.localRoot = CosmeticService.resolveLocalRoot(gameDir, eff.localDir);
        params.localEquippedFile = resolveEquipped(gameDir, configDir, eff.localEquippedFile, params.localRoot);
        params.demoCosmetics = eff.demoCosmetics;
        params.cacheMinutes = eff.cacheMinutes;
        params.dev = dev;
        params.lang = lang;

        if (state == CosmeticService.State.DISABLED) params.localMode = true;

        CosmeticService svc = new CosmeticService(params, state, CosmeticClient::releaseRenderCaches);
        service = svc;
        textures = new TextureRepository(svc);
        masks = new MaskRepository(svc);
        models = new ModelRepository(svc);
        skins = new SkinMaskService(svc);

        if (state == CosmeticService.State.ACTIVE && params.localMode) {
            Log.info("cheesecosmetic: local dev mode, assets from {}", params.localRoot == null ? "<not found>" : params.localRoot);
        } else if (state == CosmeticService.State.ACTIVE) {
            Log.info("cheesecosmetic: active, api {}", eff.apiRoot);
        }
    }

    private static Path resolveEquipped(Path gameDir, Path configDir, String configured, Path localRoot) {
        if (configured != null && !configured.isBlank()) {
            Path p = Path.of(configured);
            if (p.isAbsolute()) return p;
            Path inGame = gameDir.resolve(configured);
            if (Files.isRegularFile(inGame)) return inGame;
            Path inConfig = configDir.resolve(configured);
            if (Files.isRegularFile(inConfig)) return inConfig;
            return inGame;
        }
        return localRoot == null ? null : localRoot.resolve("equipped.json");
    }

    public static void onLogin() {
        if (service == null) return;
        lastPlayer = null;
        lastDimension = null;
        service.startSession();
    }

    public static void onLogout() {
        RenderHides.exit();
        lastPlayer = null;
        lastDimension = null;
        if (service != null) service.stopSession();
    }

    private static void releaseRenderCaches() {
        try {
            if (textures != null) textures.releaseAll();
            if (skins != null) skins.releaseAll();
            if (masks != null) masks.releaseAll();
            if (models != null) models.clear();
            CosmeticPainter.reset();
        } catch (Throwable t) {
            Log.debug("cheesecosmetic: cache release failed: {}", t.getClass().getSimpleName());
        }
    }

    public static void onClientTick() {
        RenderHides.exit();
        CosmeticService svc = service;
        if (svc == null) return;
        if (svc.rejected()) {
            if (!svc.wasRejectedNotified()) {
                svc.markRejectedNotified();
                RenderHides.exit();
                releaseRenderCaches();
            }
            return;
        }
        if (!svc.active()) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer self = mc.player;
        ClientLevel level = mc.level;
        if (self == null || level == null) return;

        ResourceKey<net.minecraft.world.level.Level> dimension = level.dimension();
        if (!self.getUUID().equals(lastPlayer) || !dimension.equals(lastDimension)) {
            if (lastPlayer != null && !dimension.equals(lastDimension)) {
                svc.clearPlayersExcept(self.getUUID());
            }
            lastPlayer = self.getUUID();
            lastDimension = dimension;
            RenderHides.exit();
            svc.triggerImmediate();
            svc.ensureCatalog();
        }
        svc.tick(self.getUUID(), nearby(level, self));
    }

    private static List<UUID> nearby(ClientLevel level, LocalPlayer self) {
        List<UUID> out = new ArrayList<>();
        double max = (double) CosmeticService.NEARBY_RADIUS * CosmeticService.NEARBY_RADIUS;
        for (Player player : level.players()) {
            if (player == self || !(player instanceof AbstractClientPlayer)) continue;
            if (player.distanceToSqr(self) <= max) {
                out.add(player.getUUID());
                if (out.size() >= 99) break;
            }
        }
        return out;
    }

    public static void onPlayerLeaveLevel(net.minecraft.world.entity.Entity entity) {
        if (!(entity instanceof Player player)) return;
        CosmeticPainter.removePlayer(player.getUUID());
        if (service == null) return;
        service.removePlayer(player.getUUID());
    }

    public static List<OutfitItem> outfit(UUID uuid, CosmeticCatalog catalog) {
        CosmeticService svc = service;
        if (svc == null || catalog == null || catalog.isEmpty()) return List.of();
        CosmeticSet set = svc.set(uuid);
        if (set.isEmpty()) return List.of();
        List<OutfitItem> out = new ArrayList<>(set.items.size());
        for (CosmeticSet.WornItem worn : set.items) {
            if (out.size() >= CosmeticSet.MAX_ITEMS) break;
            CatalogItem item = catalog.find(worn.id);
            if (item == null || item.development) continue;
            out.add(new OutfitItem(item, worn));
        }
        return out;
    }

    public static List<CatalogItem> items(List<OutfitItem> outfit) {
        List<CatalogItem> out = new ArrayList<>(outfit.size());
        for (OutfitItem entry : outfit) out.add(entry.item());
        return out;
    }

    public static boolean slim(AbstractClientPlayer player) {
        return player != null && player.getSkin().model() == PlayerSkin.Model.SLIM;
    }

    public static void prepareHides(AbstractClientPlayer player) {
        CosmeticService svc = service;
        if (svc == null || !svc.active() || player == null || player.isSpectator() || player.isInvisible()) {
            RenderHides.exit();
            return;
        }
        CosmeticCatalog catalog = svc.catalog();
        if (catalog.isEmpty()) {
            RenderHides.exit();
            return;
        }
        List<OutfitItem> outfit = outfit(player.getUUID(), catalog);
        if (outfit.isEmpty()) {
            RenderHides.exit();
            return;
        }
        List<CatalogItem> items = items(outfit);
        boolean slim = slim(player);

        RenderHides.Hides hides = new RenderHides.Hides();
        hides.playerId = player.getUUID();
        for (CatalogItem item : items) {
            if (item.hidesArmorSlot("HEAD")) hides.armorHead = true;
            if (item.hidesArmorSlot("CHEST") || item.hidesArmorSlot("ARMS")) hides.armorChest = true;
            if (item.hidesArmorSlot("LEGS")) hides.armorLegs = true;
            if (item.hidesArmorSlot("FEET")) hides.armorFeet = true;
            if (item.hidesHelmet) hides.headItem = true;
        }
        hides.regularCape = items.stream().anyMatch(dev.cheesecosmetic.render.CosmeticPainter::hasCapeTexture);

        SkinMaskService.Look look = skins().resolve(player, items, slim, masks());
        hides.maskedTexture = look.maskedTexture();
        Set<String> parts = new HashSet<>(look.coveredParts());
        hides.head = parts.contains("HEAD");
        hides.hat = parts.contains("HAT");
        hides.body = parts.contains("BODY");
        hides.jacket = parts.contains("JACKET");
        hides.rightArm = parts.contains("RIGHT_ARM");
        hides.rightSleeve = parts.contains("RIGHT_SLEEVE");
        hides.leftArm = parts.contains("LEFT_ARM");
        hides.leftSleeve = parts.contains("LEFT_SLEEVE");
        hides.rightLeg = parts.contains("RIGHT_LEG");
        hides.rightPants = parts.contains("RIGHT_PANTS");
        hides.leftLeg = parts.contains("LEFT_LEG");
        hides.leftPants = parts.contains("LEFT_PANTS");

        RenderHides.enter(hides);
    }

    public static ResourceLocation maskedTexture(AbstractClientPlayer player, ResourceLocation original) {
        if (player == null) return original;
        RenderHides.Hides hides = RenderHides.forPlayer(player.getUUID());
        if (hides == null || hides.maskedTexture == null) return original;
        return hides.maskedTexture;
    }
}
