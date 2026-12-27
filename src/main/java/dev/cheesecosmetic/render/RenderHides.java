package dev.cheesecosmetic.render;

import java.util.UUID;
import net.minecraft.resources.ResourceLocation;

public final class RenderHides {
    public static final class Hides {
        public UUID playerId;
        public boolean head;
        public boolean hat;
        public boolean body;
        public boolean jacket;
        public boolean rightArm;
        public boolean rightSleeve;
        public boolean leftArm;
        public boolean leftSleeve;
        public boolean rightLeg;
        public boolean rightPants;
        public boolean leftLeg;
        public boolean leftPants;
        public boolean headItem;
        public boolean armorHead;
        public boolean armorChest;
        public boolean armorLegs;
        public boolean armorFeet;
        public boolean regularCape;
        public ResourceLocation maskedTexture;

        public boolean forPlayer(UUID uuid) {
            return playerId != null && playerId.equals(uuid);
        }
    }

    private static final ThreadLocal<Hides> CURRENT = new ThreadLocal<>();

    private RenderHides() {
    }

    public static Hides current() {
        return CURRENT.get();
    }

    public static Hides forPlayer(UUID uuid) {
        Hides hides = CURRENT.get();
        return hides != null && hides.forPlayer(uuid) ? hides : null;
    }

    public static void enter(Hides hides) {
        if (hides == null) CURRENT.remove();
        else CURRENT.set(hides);
    }

    public static void exit() {
        CURRENT.remove();
    }
}
