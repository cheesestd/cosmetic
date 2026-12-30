package dev.cheesecosmetic.client;

import dev.cheesecosmetic.CheeseCosmetic;
import dev.cheesecosmetic.effect.EffectClient;
import dev.cheesecosmetic.render.RenderHides;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

@EventBusSubscriber(modid = CheeseCosmetic.MOD_ID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {
    }

    @SubscribeEvent
    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        CosmeticClient.onLogin();
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        try {
            EffectClient.reset();
        } catch (Throwable ignored) {
        }
        CosmeticClient.onLogout();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        try {
            CosmeticClient.onClientTick();
            EffectClient.tick();
        } catch (Throwable ignored) {

        }
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && event.getEntity() == mc.player && event.getEntity().level().isClientSide()) {
                EffectClient.onAttack(event.getTarget());
            }
        } catch (Throwable ignored) {
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        try {
            float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            EffectClient.render(event.getPoseStack(), event.getCamera(), partial);
        } catch (Throwable ignored) {
        }
    }

    @SubscribeEvent
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        try {
            if (event.getEntity() instanceof AbstractClientPlayer player) {
                CosmeticClient.prepareHides(player);
            } else {
                RenderHides.exit();
            }
        } catch (Throwable ignored) {
            RenderHides.exit();
        }
    }

    @SubscribeEvent
    public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        RenderHides.exit();
    }

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        try {
            if (event.getLevel().isClientSide() && event.getEntity() instanceof LocalPlayer) {
                RenderHides.exit();
            } else if (event.getLevel().isClientSide()) {
                CosmeticClient.onPlayerLeaveLevel(event.getEntity());
            }
        } catch (Throwable ignored) {
        }
    }
}
