package dev.cheesecosmetic.mixin;

import dev.cheesecosmetic.render.RenderHides;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void cheesecosmetic$applyHides(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                                      float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof AbstractClientPlayer player)) return;
        RenderHides.Hides h = RenderHides.forPlayer(player.getUUID());
        if (h == null) return;
        PlayerModel<?> self = (PlayerModel<?>) (Object) this;
        if (h.head) {
            self.head.visible = false;
            self.hat.visible = false;
        }
        if (h.hat) self.hat.visible = false;
        if (h.body) {
            self.body.visible = false;
            self.jacket.visible = false;
        }
        if (h.jacket) self.jacket.visible = false;
        if (h.rightArm) {
            self.rightArm.visible = false;
            self.rightSleeve.visible = false;
        }
        if (h.rightSleeve) self.rightSleeve.visible = false;
        if (h.leftArm) {
            self.leftArm.visible = false;
            self.leftSleeve.visible = false;
        }
        if (h.leftSleeve) self.leftSleeve.visible = false;
        if (h.rightLeg) {
            self.rightLeg.visible = false;
            self.rightPants.visible = false;
        }
        if (h.rightPants) self.rightPants.visible = false;
        if (h.leftLeg) {
            self.leftLeg.visible = false;
            self.leftPants.visible = false;
        }
        if (h.leftPants) self.leftPants.visible = false;
    }
}
