package dev.cheesecosmetic.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.cheesecosmetic.Log;
import dev.cheesecosmetic.client.CosmeticClient;
import dev.cheesecosmetic.client.CosmeticClient.OutfitItem;
import dev.cheesecosmetic.client.CosmeticService;
import dev.cheesecosmetic.client.ModelRepository;
import dev.cheesecosmetic.client.TextureRepository;
import dev.cheesecosmetic.data.CatalogItem;
import dev.cheesecosmetic.data.CosmeticCatalog;
import dev.cheesecosmetic.model.Animation;
import dev.cheesecosmetic.model.Atlas;
import dev.cheesecosmetic.model.CapeTexture;
import dev.cheesecosmetic.model.Cover;
import dev.cheesecosmetic.model.Geometry;
import dev.cheesecosmetic.model.Rig;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Quaternionf;

public final class CosmeticPainter {
    private static final float PX = 1.0f / 16.0f;
    private static final int FULLBRIGHT = 0xF000F0;
    private static final int MAX_FAILURES = 3;
    private static final Map<String, Integer> failed = new ConcurrentHashMap<>();

    private CosmeticPainter() {
    }

    public static void reset() {
        failed.clear();
        ParticlePainter.reset();
    }

    public static void removePlayer(java.util.UUID playerId) {
        ParticlePainter.removePlayer(playerId);
    }

    public static boolean hasCapePreviewFallback(CatalogItem item) {
        return item != null && "CAPE".equalsIgnoreCase(item.slot) && item.textureAsset == null
            && CapeTexture.isMannequinPreview(item.preview);
    }

    public static boolean hasCapeTexture(CatalogItem item) {
        if (item == null || !"CAPE".equalsIgnoreCase(item.slot)) return false;
        if (item.textureAsset != null) return true;
        for (CatalogItem.Variant variant : item.variants) {
            if (variant.textureAsset != null) return true;
        }
        return hasCapePreviewFallback(item);
    }

    public static void render(PlayerModel<AbstractClientPlayer> model, PoseStack poseStack, MultiBufferSource buffer,
                              int packedLight, AbstractClientPlayer player, float ageInTicks) {
        CosmeticService service = CosmeticClient.service();
        if (service == null || !service.active() || player == null) return;
        CosmeticCatalog catalog = service.catalog();
        if (catalog.isEmpty()) return;
        List<OutfitItem> outfit = CosmeticClient.outfit(player.getUUID(), catalog);
        if (outfit.isEmpty()) return;
        boolean slim = CosmeticClient.slim(player);
        float seconds = ageInTicks / 20.0f;
        List<CatalogItem> coverItems = CosmeticClient.items(outfit);
        for (OutfitItem entry : outfit) {
            String id = entry.item().id;
            if (failed.getOrDefault(id, 0) >= MAX_FAILURES) continue;
            try {
                drawItem(model, player, poseStack, buffer, packedLight, entry, coverItems, slim, seconds);
            } catch (Throwable t) {
                int count = failed.merge(id, 1, Integer::sum);
                if (count == 1) Log.warn("cheesecosmetic: failed to draw {} ({})", id, t);
                if (count == MAX_FAILURES) Log.warn("cheesecosmetic: {} failed {} times and is hidden for this session", id, count);
            }
        }
    }

    private static void drawItem(PlayerModel<AbstractClientPlayer> model, AbstractClientPlayer player, PoseStack poseStack,
                                 MultiBufferSource buffer, int packedLight, OutfitItem entry, List<CatalogItem> coverItems,
                                 boolean slim, float seconds) {
        CatalogItem item = entry.item();
        if (item.development || item.model == null || !ModelRepository.safeModelId(item.model)) return;
        CatalogItem.Variant variant = item.pickVariant(entry.worn().variant);
        String textureAsset = variant != null && variant.textureAsset != null ? variant.textureAsset : item.textureAsset;
        String previewKey = null;
        if (textureAsset == null && hasCapePreviewFallback(item)) {
            previewKey = "cape-preview:" + item.id + ":" + item.preview;
        }
        if (textureAsset == null && previewKey == null) return;
        String glowAsset = variant != null && variant.glowAsset != null ? variant.glowAsset : item.glowAsset;

        ModelRepository models = CosmeticClient.models();
        TextureRepository textures = CosmeticClient.textures();
        models.ensure(item, slim);
        if (textureAsset != null) textures.ensure(textureAsset);
        else textures.ensurePreview(previewKey, item.preview);
        if (glowAsset != null) textures.ensure(glowAsset);

        ModelRepository.ReadyModel ready = models.get(item, slim);
        if (ready == null) return;
        TextureRepository.RenderTex tex = textures.get(textureAsset != null ? textureAsset : previewKey);
        if (tex == null) return;
        TextureRepository.RenderTex glow = glowAsset != null ? textures.get(glowAsset) : null;

        Animation.Clip clip = Animation.pickClip(ready.clips(), item.animation);
        Rig rig = ready.rig();
        if (!rig.bones.isEmpty()) {
            int frames = Atlas.atlasFrames(tex.width, tex.height, ready.textureWidth(), ready.textureHeight());
            float share = (float) Atlas.atlasWidthShare(tex.width, ready.textureWidth());
            int frame = frames > 1 ? (int) (seconds * Atlas.FPS) % frames : 0;
            boolean[] hidden = hiddenJoints(rig, item, coverItems);

            VertexConsumer base = buffer.getBuffer(RenderType.entityTranslucent(tex.location));
            drawPass(model, poseStack, base, packedLight, rig, hidden, clip, seconds, share, frame, frames);
            if (glow != null) {
                VertexConsumer glowBuffer = buffer.getBuffer(RenderType.entityTranslucent(glow.location));
                drawPass(model, poseStack, glowBuffer, FULLBRIGHT, rig, hidden, clip, seconds, share, frame, frames);
            }
        }
        if (clip != null && !clip.particles.isEmpty()) {
            ParticlePainter.render(player, item, clip, tex, poseStack, buffer, packedLight, seconds);
        }
    }

    private static void drawPass(PlayerModel<AbstractClientPlayer> model, PoseStack poseStack, VertexConsumer consumer,
                                 int light, Rig rig, boolean[] hidden, Animation.Clip clip, float seconds,
                                 float share, int frame, int frames) {
        for (int i = 0; i < rig.bones.size(); i++) {
            if (hidden[i]) continue;
            Rig.RigBone bone = rig.bones.get(i);
            if (bone.quads.isEmpty()) continue;
            poseStack.pushPose();
            try {
                applyAnchor(model, bone.anchor, poseStack);
                applyChain(poseStack, rig, i, clip, seconds);
                drawQuads(poseStack, consumer, light, bone.quads, share, frame, frames);
            } finally {
                poseStack.popPose();
            }
        }
    }

    private static boolean[] hiddenJoints(Rig rig, CatalogItem item, List<CatalogItem> coverItems) {
        List<Cover.CoverBone> bones = new ArrayList<>(rig.bones.size());
        for (Rig.RigBone bone : rig.bones) bones.add(new Cover.CoverBone(bone.name, bone.parent, bone.side));
        return Cover.hiddenJoints(bones, Cover.pieceCover(coverItems, item));
    }

    private static void applyAnchor(PlayerModel<?> model, Rig.Anchor anchor, PoseStack poseStack) {
        if (anchor == null) return;
        switch (anchor) {
            case ROOT -> {
            }
            case HEAD -> applyPart(poseStack, model.head);
            case BODY -> applyPart(poseStack, model.body);
            case CAPE -> {
                applyPart(poseStack, model.body);
                poseStack.translate(0.0f, 0.0f, 2.0f * PX);
            }
            case RIGHT_ARM -> applyPart(poseStack, model.rightArm);
            case LEFT_ARM -> applyPart(poseStack, model.leftArm);
            case RIGHT_LEG -> applyPart(poseStack, model.rightLeg);
            case LEFT_LEG -> applyPart(poseStack, model.leftLeg);
        }
    }

    private static void applyPart(PoseStack poseStack, ModelPart part) {
        poseStack.translate(part.x * PX, part.y * PX, part.z * PX);
        rotateModelPart(poseStack, part);
    }

    private static void rotateModelPart(PoseStack poseStack, ModelPart part) {
        if (part.xRot != 0.0F || part.yRot != 0.0F || part.zRot != 0.0F) {
            poseStack.mulPose(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot));
        }
        if (part.xScale != 1.0F || part.yScale != 1.0F || part.zScale != 1.0F) {
            poseStack.scale(part.xScale, part.yScale, part.zScale);
        }
    }

    private static void applyChain(PoseStack poseStack, Rig rig, int index, Animation.Clip clip, float seconds) {
        int depth = 0;
        int at = index;
        int[] chain = new int[32];
        while (at >= 0 && depth < chain.length) {
            chain[depth++] = at;
            at = rig.bones.get(at).parent;
        }
        for (int k = depth - 1; k >= 0; k--) {
            Rig.RigBone bone = rig.bones.get(chain[k]);
            Animation.BonePose pose = clip != null ? Animation.poseOf(clip, bone.name, seconds) : null;
            double px = bone.offset[0] + (pose != null ? pose.position()[0] : 0.0);
            double py = bone.offset[1] + (pose != null ? pose.position()[1] : 0.0);
            double pz = bone.offset[2] + (pose != null ? pose.position()[2] : 0.0);
            poseStack.translate((float) px * PX, (float) py * PX, (float) pz * PX);
            rotateDegreesZYX(poseStack, bone.rotation[0], bone.rotation[1], bone.rotation[2]);
            if (pose != null) {
                double[] rot = pose.rotation();
                rotateDegreesZYX(poseStack, rot[0], rot[1], rot[2]);
                double[] scale = pose.scale();
                if (scale[0] != 1.0 || scale[1] != 1.0 || scale[2] != 1.0) {
                    poseStack.scale((float) scale[0], (float) scale[1], (float) scale[2]);
                }
            }
        }
    }

    private static void rotateDegreesZYX(PoseStack poseStack, double xDeg, double yDeg, double zDeg) {
        if (xDeg == 0.0 && yDeg == 0.0 && zDeg == 0.0) return;
        final float D = (float) (Math.PI / 180.0);
        poseStack.mulPose(new Quaternionf().rotationZYX((float) zDeg * D, (float) yDeg * D, (float) xDeg * D));
    }

    private static void drawQuads(PoseStack poseStack, VertexConsumer consumer, int light, List<Geometry.Quad> quads,
                                  float share, int frame, int frames) {
        PoseStack.Pose pose = poseStack.last();
        for (Geometry.Quad quad : quads) {
            double[] p = quad.positions();
            double[] uv = quad.uvs();

            double ax = p[3] - p[0], ay = p[4] - p[1], az = p[5] - p[2];
            double bx = p[6] - p[0], by = p[7] - p[1], bz = p[8] - p[2];
            float nx = (float) (ay * bz - az * by);
            float ny = (float) (az * bx - ax * bz);
            float nz = (float) (ax * by - ay * bx);
            double len = Math.sqrt((double) nx * nx + (double) ny * ny + (double) nz * nz);
            if (len > 1e-9) {
                nx = (float) (nx / len);
                ny = (float) (ny / len);
                nz = (float) (nz / len);
            } else {
                nx = 0;
                ny = 1;
                nz = 0;
            }
            for (int k = 0; k < 4; k++) {
                float x = (float) (p[k * 3] * PX);
                float y = (float) (p[k * 3 + 1] * PX);
                float z = (float) (p[k * 3 + 2] * PX);
                float u = (float) (uv[k * 2] * share);
                float v = (float) ((uv[k * 2 + 1] + frame) / (double) frames);
                consumer.addVertex(pose.pose(), x, y, z)
                    .setColor(255, 255, 255, 255)
                    .setUv(u, v)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, nx, ny, nz);
            }
        }
    }
}
