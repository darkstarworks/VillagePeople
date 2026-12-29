package com.darkstarworks.villagepeople.state;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

//? if >=1.21.11 {
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
//?} else {
/*import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.WanderingTrader;
*///?}

/** Work out which villager you trade with, as only the server knows for sure. */
public final class ClientTradingTracker {
    private static final double SEARCH_RADIUS = 6.5;
    private static final long RECENT_LOOK_WINDOW_TICKS = 40L;

    private static int activeMerchantEntityId = -1;
    private static int activeContainerId = -1;
    private static int lastLevelIdentity = 0;

    private static int lastLookedAtMerchantId = -1;
    private static long lastLookedAtGameTime = Long.MIN_VALUE;

    private ClientTradingTracker() {}

    /** Describe one villager you may be trading with. */
    public record Candidate(
            int entityId,
            boolean isVillager,
            int villagerLevel,
            double distanceSq,
            double lookDot,
            boolean isCrosshair,
            boolean isRecentLook
    ) {}

    public static void onMerchantOffers(
            @Nullable ClientLevel level,
            int containerId,
            boolean showProgress,
            int villagerLevel
    ) {
        if (level == null) {
            return;
        }
        syncLevel(level);
        if (containerId == activeContainerId && activeMerchantEntityId >= 0) {
            Entity existing = level.getEntity(activeMerchantEntityId);
            if (existing instanceof AbstractVillager av && av.isAlive() && !av.isBaby()) {
                return;
            }
        }
        Minecraft mc = Minecraft.getInstance();
        int resolved = resolveBestMerchant(mc, level, showProgress, villagerLevel, true);
        activeMerchantEntityId = resolved;
        activeContainerId = containerId;
    }

    public static boolean isTradingWith(@Nullable Minecraft mc, @Nullable LivingEntity entity) {
        if (mc == null || entity == null || mc.level == null) {
            return false;
        }
        syncLevel(mc.level);

        Screen screen = currentScreen(mc);
        if (!(screen instanceof MerchantScreen)) {
            if (activeMerchantEntityId >= 0 || activeContainerId >= 0) {
                activeMerchantEntityId = -1;
                activeContainerId = -1;
            }
            rememberCrosshairMerchant(mc);
            return false;
        }

        if (activeMerchantEntityId < 0) {
            activeMerchantEntityId = resolveBestMerchant(mc, mc.level, true, 0, false);
        }
        return entity.getId() == activeMerchantEntityId;
    }

    public static int selectBestCandidate(
            List<Candidate> candidates,
            boolean filterByKind,
            boolean expectVillager,
            int expectedLevel
    ) {
        int bestId = -1;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (Candidate c : candidates) {
            double score = 0.0;
            if (c.isCrosshair()) {
                score += 100.0;
            } else if (c.isRecentLook()) {
                score += 45.0;
            }
            if (filterByKind) {
                score += (c.isVillager() == expectVillager) ? 28.0 : -24.0;
                if (expectVillager && c.isVillager() && expectedLevel > 0 && c.villagerLevel() == expectedLevel) {
                    score += 12.0;
                }
            }
            score += c.lookDot() * 20.0;
            score -= Math.sqrt(Math.max(0.0, c.distanceSq())) * 2.5;
            if (score > bestScore) {
                bestScore = score;
                bestId = c.entityId();
            }
        }
        return bestId;
    }

    /** Set the trading villager by hand in tests. */
    public static void setActiveForTesting(int entityId, int containerId) {
        activeMerchantEntityId = entityId;
        activeContainerId = containerId;
    }

    public static int activeMerchantEntityId() {
        return activeMerchantEntityId;
    }

    public static void clear() {
        activeMerchantEntityId = -1;
        activeContainerId = -1;
        lastLevelIdentity = 0;
        lastLookedAtMerchantId = -1;
        lastLookedAtGameTime = Long.MIN_VALUE;
    }

    private static void syncLevel(ClientLevel level) {
        int identity = System.identityHashCode(level);
        if (identity != lastLevelIdentity) {
            activeMerchantEntityId = -1;
            activeContainerId = -1;
            lastLookedAtMerchantId = -1;
            lastLookedAtGameTime = Long.MIN_VALUE;
            lastLevelIdentity = identity;
        }
    }

    private static void rememberCrosshairMerchant(Minecraft mc) {
        if (mc.level == null) {
            return;
        }
        Entity picked = mc.crosshairPickEntity;
        if (picked instanceof AbstractVillager av && av.isAlive() && !av.isBaby()) {
            lastLookedAtMerchantId = av.getId();
            lastLookedAtGameTime = mc.level.getGameTime();
        }
    }

    private static int resolveBestMerchant(
            @Nullable Minecraft mc,
            ClientLevel level,
            boolean showProgress,
            int villagerLevel,
            boolean filterByKind
    ) {
        if (mc == null || mc.player == null) {
            return -1;
        }
        Vec3 playerEyes = mc.player.getEyePosition(1.0F);
        Vec3 lookVec = mc.player.getViewVector(1.0F).normalize();
        long gameTime = level.getGameTime();
        Entity crosshair = mc.crosshairPickEntity;
        boolean recentLookValid = lastLookedAtMerchantId >= 0
                && gameTime >= lastLookedAtGameTime
                && (gameTime - lastLookedAtGameTime) <= RECENT_LOOK_WINDOW_TICKS;

        AABB box = mc.player.getBoundingBox().inflate(SEARCH_RADIUS);
        List<AbstractVillager> nearby = level.getEntitiesOfClass(AbstractVillager.class, box);
        if (nearby.isEmpty()) {
            return -1;
        }

        java.util.ArrayList<Candidate> candidates = new java.util.ArrayList<>(nearby.size());
        for (AbstractVillager av : nearby) {
            if (!av.isAlive() || av.isBaby() || av.isSleeping()) {
                continue;
            }
            boolean isVillager = av instanceof Villager;
            if (!isVillager && !(av instanceof WanderingTrader)) {
                continue;
            }
            int levelVal = 0;
            if (av instanceof Villager villager) {
                VillagerData data = villager.getVillagerData();
                if (data != null) {
                    //? if >=1.21.11 {
                    levelVal = data.level();
                    //?} else {
                    /*levelVal = data.getLevel();
                    *///?}
                }
            }
            Vec3 toEntity = av.getEyePosition(1.0F).subtract(playerEyes);
            double distSq = toEntity.lengthSqr();
            double dot = distSq > 1e-6 ? lookVec.dot(toEntity.normalize()) : 1.0;
            boolean isCrosshair = crosshair != null && crosshair.getId() == av.getId();
            boolean isRecent = recentLookValid && av.getId() == lastLookedAtMerchantId;
            candidates.add(new Candidate(av.getId(), isVillager, levelVal, distSq, dot, isCrosshair, isRecent));
        }
        return selectBestCandidate(candidates, filterByKind, showProgress, villagerLevel);
    }

    @Nullable
    private static Screen currentScreen(Minecraft mc) {
        //? if >=26.4 {
        return mc.gui != null ? mc.gui.screen() : null;
        //?} else {
        /*return mc.screen;
        *///?}
    }
}
