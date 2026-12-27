package dev.cheesecosmetic.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.cheesecosmetic.render.RenderHides;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CapeLayer.class)
public abstract class CapeLayerMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void cheesecosmetic$hideCape(PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractClientPlayer player,
                                    float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                                    float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (player == null) return;
        RenderHides.Hides h = RenderHides.forPlayer(player.getUUID());
        if (h != null && h.regularCape) ci.cancel();
    }
}
