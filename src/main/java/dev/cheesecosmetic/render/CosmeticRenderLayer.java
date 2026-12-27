package dev.cheesecosmetic.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.cheesecosmetic.Log;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

public final class CosmeticRenderLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public CosmeticRenderLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        try {
            if (player == null || player.isSpectator() || player.isInvisible()) return;
            CosmeticPainter.render(this.getParentModel(), poseStack, buffer, packedLight, player, ageInTicks);
        } catch (Throwable t) {
            Log.warnOnce("layer-render", "cheesecosmetic: cosmetic layer failed ({})", t.getClass().getSimpleName());
        }
    }
}
