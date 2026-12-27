package dev.cheesecosmetic.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.cheesecosmetic.render.RenderHides;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidArmorLayer.class)
public abstract class HumanoidArmorLayerMixin {
    @Inject(
        method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void cheesecosmetic$hideArmor(PoseStack poseStack, MultiBufferSource buffer, LivingEntity entity, EquipmentSlot slot,
                                     int packedLight, HumanoidModel<?> model, float limbSwing, float limbSwingAmount,
                                     float partialTick, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof AbstractClientPlayer player)) return;
        RenderHides.Hides h = RenderHides.forPlayer(player.getUUID());
        if (h == null) return;
        boolean hide = switch (slot) {
            case HEAD -> h.armorHead;
            case CHEST -> h.armorChest;
            case LEGS -> h.armorLegs;
            case FEET -> h.armorFeet;
            default -> false;
        };
        if (hide) ci.cancel();
    }
}
