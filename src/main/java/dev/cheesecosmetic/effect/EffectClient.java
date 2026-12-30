package dev.cheesecosmetic.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.cheesecosmetic.client.CosmeticClient;
import dev.cheesecosmetic.client.CosmeticService;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class EffectClient {
    private static int targetId = -1;
    private static float lastHealth = -1;
    private static int lastHurt = -1;
    private static boolean everHit;
    private static long hitAt;
    private static long swingAt;
    private static boolean killed;
    private static double lastX;
    private static double lastY;
    private static double lastZ;
    private static float lastHeight = 1.8f;

    private EffectClient() {
    }

    public static void reset() {
        resetWatch();
        EffectRenderer.reset();
    }

    private static void resetWatch() {
        targetId = -1;
        lastHealth = -1;
        lastHurt = -1;
        everHit = false;
        hitAt = 0;
        swingAt = 0;
        killed = false;
        lastX = 0;
        lastY = 0;
        lastZ = 0;
        lastHeight = 1.8f;
    }

    public static void onAttack(Entity target) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer self = mc.player;
        if (self == null || mc.level == null || target == null || target == self) return;
        if (!mc.level.isClientSide()) return;
        int id = target.getId();
        if (id != targetId) {
            resetWatch();
            targetId = id;
        }
        long now = System.currentTimeMillis();
        swingAt = now;
        everHit = false;
        killed = false;
        lastHurt = -1;
        lastHealth = target instanceof LivingEntity living ? living.getHealth() : -1f;
        remember(target);
    }

    private static void remember(Entity entity) {
        lastX = entity.getX();
        lastY = entity.getY();
        lastZ = entity.getZ();
        lastHeight = Math.max(0.3f, entity.getBbHeight());
    }

    public static void tick() {
        long now = System.currentTimeMillis();
        EffectRenderer.tick(now);
        if (targetId == -1) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer self = mc.player;
        if (self == null || mc.level == null) {
            resetWatch();
            return;
        }
        Entity entity = mc.level.getEntity(targetId);
        if (entity == null) {
            if (now - swingAt > 3000 && !everHit) resetWatch();
            else if (killed && now - hitAt > 4000) resetWatch();
            return;
        }
        if (!(entity instanceof LivingEntity living)) {
            resetWatch();
            return;
        }
        remember(entity);
        float health = living.getHealth();
        int hurt = living.hurtTime;
        boolean hurtFresh = lastHurt < 0 ? hurt >= 8 : hurt > lastHurt;
        boolean healthDropped = lastHealth >= 0 && health < lastHealth - 0.001f;
        if (hurtFresh || healthDropped) {
            if (!everHit) {
                everHit = true;
                hitAt = now;
            }
        }
        lastHurt = hurt;
        if (lastHealth < 0 || health < lastHealth) lastHealth = health;

        boolean dead = health <= 0f || living.isDeadOrDying();
        if (dead && everHit && !killed && now - hitAt <= 3000) {
            killed = true;
            triggerKill(living);
        }
        if (everHit && now - hitAt > 4000) resetWatch();
    }

    private static void triggerKill(LivingEntity target) {
        CosmeticService service = CosmeticClient.service();
        if (service == null || !service.active()) return;
        String style = service.effectStyle("kill_effect");
        if (style == null || style.isEmpty()) return;
        EffectRenderer.spawnKill(style, target.getX(), target.getY(), target.getZ(), System.currentTimeMillis());
    }

    public static String auraStyle() {
        CosmeticService service = CosmeticClient.service();
        if (service == null || !service.active()) return null;
        return service.effectStyle("aura");
    }

    public static void render(PoseStack poseStack, Camera camera, float partialTick) {
        EffectRenderer.render(poseStack, camera, partialTick, System.currentTimeMillis(), auraStyle());
    }
}
