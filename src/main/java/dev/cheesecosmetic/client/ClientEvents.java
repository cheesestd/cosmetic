package dev.cheesecosmetic.client;

import dev.cheesecosmetic.CheeseCosmetic;
import dev.cheesecosmetic.render.RenderHides;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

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
        CosmeticClient.onLogout();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        try {
            CosmeticClient.onClientTick();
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
