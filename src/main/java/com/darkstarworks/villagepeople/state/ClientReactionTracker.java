package com.darkstarworks.villagepeople.state;

import com.darkstarworks.villagepeople.animation.AnimationMath;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
//? if >=1.21.11 {
import net.minecraft.world.entity.npc.villager.AbstractVillager;
//?} else {
/*import net.minecraft.world.entity.npc.AbstractVillager;
*///?}

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Pure client-side reaction tracker mapping emitted mob sound events (villager yes/no/trade/
 * ambient/work/celebrate/hurt, wandering trader, and raid mobs) and synced vanilla entity
 * events (hearts, angry clouds, happy sparkles, raid sweat) to smooth timed facial and
 * head/nose expression envelopes. Works on any vanilla or modded multiplayer server.
 */
public final class ClientReactionTracker {
    private static final double SOUND_MATCH_RADIUS = 2.6;
    private static final int PRUNE_THRESHOLD = 64;

    private record Entry(
            VillagePeopleState.ReactionKind kind,
            long startGameTime,
            int durationTicks,
            int priority
    ) {}

    private static final Map<Integer, Entry> ACTIVE = new HashMap<>();

    private ClientReactionTracker() {}

    /**
     * Maps a vanilla Minecraft sound event path (e.g. {@code entity.villager.yes},
     * {@code entity.villager.work_librarian}, {@code entity.wandering_trader.trade})
     * to a facial expression reaction kind.
     */
    public static VillagePeopleState.ReactionKind classifySoundPath(@Nullable String soundPath) {
        if (soundPath == null || soundPath.isEmpty()) {
            return VillagePeopleState.ReactionKind.NONE;
        }
        if (soundPath.startsWith("entity.villager.")) {
            String suffix = soundPath.substring("entity.villager.".length());
            if (suffix.startsWith("work_")) {
                return VillagePeopleState.ReactionKind.WORKING;
            }
            return switch (suffix) {
                case "yes", "celebrate" -> VillagePeopleState.ReactionKind.HAPPY;
                case "no" -> VillagePeopleState.ReactionKind.ANNOYED;
                case "trade" -> VillagePeopleState.ReactionKind.CURIOUS;
                case "ambient" -> VillagePeopleState.ReactionKind.TALKING;
                case "hurt" -> VillagePeopleState.ReactionKind.STARTLED;
                default -> VillagePeopleState.ReactionKind.NONE;
            };
        }
        if (soundPath.startsWith("entity.wandering_trader.")) {
            String suffix = soundPath.substring("entity.wandering_trader.".length());
            return switch (suffix) {
                case "yes", "reappeared" -> VillagePeopleState.ReactionKind.HAPPY;
                case "no" -> VillagePeopleState.ReactionKind.ANNOYED;
                case "trade", "drink_milk", "drink_potion" -> VillagePeopleState.ReactionKind.CURIOUS;
                case "ambient" -> VillagePeopleState.ReactionKind.TALKING;
                case "hurt" -> VillagePeopleState.ReactionKind.STARTLED;
                default -> VillagePeopleState.ReactionKind.NONE;
            };
        }
        if (soundPath.startsWith("entity.cat.")) {
            String suffix = soundPath.substring("entity.cat.".length());
            return switch (suffix) {
                case "purr", "purreow", "eat" -> VillagePeopleState.ReactionKind.HAPPY;
                case "hiss" -> VillagePeopleState.ReactionKind.ANNOYED;
                case "beg_for_food" -> VillagePeopleState.ReactionKind.CURIOUS;
                case "ambient", "stray_ambient" -> VillagePeopleState.ReactionKind.TALKING;
                case "hurt" -> VillagePeopleState.ReactionKind.STARTLED;
                default -> VillagePeopleState.ReactionKind.NONE;
            };
        }
        if (soundPath.startsWith("entity.llama.")) {
            String suffix = soundPath.substring("entity.llama.".length());
            return switch (suffix) {
                case "spit", "angry" -> VillagePeopleState.ReactionKind.ANNOYED;
                case "eat" -> VillagePeopleState.ReactionKind.HAPPY;
                case "ambient" -> VillagePeopleState.ReactionKind.TALKING;
                case "hurt" -> VillagePeopleState.ReactionKind.STARTLED;
                default -> VillagePeopleState.ReactionKind.NONE;
            };
        }
        if (soundPath.startsWith("entity.copper_golem")) {
            if (soundPath.endsWith(".spin")) {
                return VillagePeopleState.ReactionKind.CURIOUS;
            }
            if (soundPath.endsWith(".hurt")) {
                return VillagePeopleState.ReactionKind.STARTLED;
            }
            if (soundPath.endsWith(".item_get") || soundPath.endsWith(".item_drop")) {
                return VillagePeopleState.ReactionKind.WORKING;
            }
        }
        if (soundPath.equals("item.crossbow.shoot")) {
            return VillagePeopleState.ReactionKind.WORKING;
        }
        if (soundPath.endsWith(".celebrate")) {
            return VillagePeopleState.ReactionKind.HAPPY;
        }
        if (soundPath.startsWith("entity.witch.") || soundPath.startsWith("entity.pillager.")
                || soundPath.startsWith("entity.vindicator.") || soundPath.startsWith("entity.evoker.")
                || soundPath.startsWith("entity.illusioner.") || soundPath.startsWith("entity.ravager.")
                || soundPath.startsWith("entity.vex.") || soundPath.startsWith("entity.allay.")) {
            if (soundPath.endsWith(".ambient") || soundPath.endsWith(".ambient_with_item")
                    || soundPath.endsWith(".ambient_without_item")) {
                return VillagePeopleState.ReactionKind.TALKING;
            }
            if (soundPath.endsWith(".hurt") || soundPath.endsWith(".stunned")) {
                return VillagePeopleState.ReactionKind.STARTLED;
            }
        }
        return VillagePeopleState.ReactionKind.NONE;
    }

    /**
     * Maps synced vanilla villager entity event IDs (from {@code ClientboundEntityEventPacket}):
     * <ul>
     *   <li>12 = Hearts (breeding) -&gt; HAPPY</li>
     *   <li>13 = Angry storm clouds -&gt; ANNOYED</li>
     *   <li>14 = Happy green sparkles (trade/level-up/gossip) -&gt; HAPPY</li>
     *   <li>42 = Sweat splash during active raid -&gt; STARTLED</li>
     * </ul>
     */
    public static VillagePeopleState.ReactionKind classifyEntityEvent(byte eventId) {
        return switch (eventId) {
            case 12, 14 -> VillagePeopleState.ReactionKind.HAPPY;
            case 13 -> VillagePeopleState.ReactionKind.ANNOYED;
            case 42 -> VillagePeopleState.ReactionKind.STARTLED;
            default -> VillagePeopleState.ReactionKind.NONE;
        };
    }

    public static int durationTicks(VillagePeopleState.ReactionKind kind) {
        return switch (kind) {
            case HAPPY -> 28;
            case ANNOYED -> 32;
            case CURIOUS -> 30;
            case TALKING -> 20;
            case WORKING -> 28;
            case STARTLED -> 36;
            case NONE -> 0;
        };
    }

    public static int priority(VillagePeopleState.ReactionKind kind) {
        return switch (kind) {
            case STARTLED -> 5;
            case ANNOYED -> 4;
            case HAPPY -> 4;
            case CURIOUS -> 3;
            case WORKING -> 2;
            case TALKING -> 1;
            case NONE -> 0;
        };
    }

    /**
     * Smooth attack-hold-release envelope in [0, 1] for progress in [0, 1].
     */
    public static float envelope(float progress) {
        if (progress <= 0.0F || progress >= 1.0F) {
            return 0.0F;
        }
        if (progress < 0.16F) {
            return AnimationMath.smoothstep(0.0F, 0.16F, progress);
        }
        if (progress > 0.68F) {
            return 1.0F - AnimationMath.smoothstep(0.68F, 1.0F, progress);
        }
        return 1.0F;
    }

    public static void record(int entityId, VillagePeopleState.ReactionKind kind, long gameTime) {
        if (kind == null || kind == VillagePeopleState.ReactionKind.NONE) {
            return;
        }
        int prio = priority(kind);
        Entry existing = ACTIVE.get(entityId);
        if (existing != null) {
            long age = gameTime - existing.startGameTime;
            if (age >= 0 && age < existing.durationTicks && existing.priority > prio) {
                return;
            }
        }
        ACTIVE.put(entityId, new Entry(kind, gameTime, durationTicks(kind), prio));
        if (ACTIVE.size() > PRUNE_THRESHOLD) {
            pruneExpired(gameTime);
        }
    }

    public static void onEntityEvent(@Nullable Entity entity, byte eventId) {
        if (!(entity instanceof AbstractVillager) || entity.level() == null) {
            return;
        }
        VillagePeopleState.ReactionKind kind = classifyEntityEvent(eventId);
        if (kind != VillagePeopleState.ReactionKind.NONE) {
            record(entity.getId(), kind, entity.level().getGameTime());
        }
    }

    public static void onEntitySound(@Nullable ClientLevel level, int entityId, @Nullable String soundPath) {
        if (level == null) {
            return;
        }
        VillagePeopleState.ReactionKind kind = classifySoundPath(soundPath);
        if (kind == VillagePeopleState.ReactionKind.NONE) {
            return;
        }
        Entity entity = level.getEntity(entityId);
        if (entity instanceof LivingEntity living && matchesSoundSource(living, soundPath)) {
            record(entityId, kind, level.getGameTime());
        }
    }

    public static void onSoundAt(
            @Nullable ClientLevel level,
            @Nullable String soundPath,
            double x,
            double y,
            double z
    ) {
        if (level == null || soundPath == null) {
            return;
        }
        VillagePeopleState.ReactionKind kind = classifySoundPath(soundPath);
        if (kind == VillagePeopleState.ReactionKind.NONE) {
            return;
        }
        AABB box = new AABB(
                x - SOUND_MATCH_RADIUS, y - SOUND_MATCH_RADIUS, z - SOUND_MATCH_RADIUS,
                x + SOUND_MATCH_RADIUS, y + SOUND_MATCH_RADIUS, z + SOUND_MATCH_RADIUS
        );
        LivingEntity best = null;
        double bestDistSq = SOUND_MATCH_RADIUS * SOUND_MATCH_RADIUS;
        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (!matchesSoundSource(candidate, soundPath)) {
                continue;
            }
            double dx = candidate.getX() - x;
            double dy = (candidate.getY() + candidate.getBbHeight() * 0.5) - y;
            double dz = candidate.getZ() - z;
            double d2 = dx * dx + dy * dy + dz * dz;
            if (d2 < bestDistSq) {
                bestDistSq = d2;
                best = candidate;
            }
        }
        if (best != null) {
            record(best.getId(), kind, level.getGameTime());
        }
    }

    private static boolean matchesSoundSource(LivingEntity entity, @Nullable String soundPath) {
        if (soundPath == null) {
            return false;
        }
        VillagePeopleState.MobKind mobKind = VillagePeopleStateExtractor.classifyMob(entity);
        if (mobKind == VillagePeopleState.MobKind.NONE) {
            return false;
        }
        if (soundPath.startsWith("entity.villager.")) {
            return mobKind == VillagePeopleState.MobKind.VILLAGER;
        }
        if (soundPath.startsWith("entity.wandering_trader.")) {
            return mobKind == VillagePeopleState.MobKind.WANDERING_TRADER;
        }
        if (soundPath.startsWith("entity.witch.")) {
            return mobKind == VillagePeopleState.MobKind.WITCH;
        }
        if (soundPath.startsWith("entity.pillager.")) {
            return mobKind == VillagePeopleState.MobKind.PILLAGER;
        }
        if (soundPath.startsWith("entity.vindicator.")) {
            return mobKind == VillagePeopleState.MobKind.VINDICATOR;
        }
        if (soundPath.startsWith("entity.evoker.")) {
            return mobKind == VillagePeopleState.MobKind.EVOKER;
        }
        if (soundPath.startsWith("entity.illusioner.")) {
            return mobKind == VillagePeopleState.MobKind.ILLUSIONER;
        }
        if (soundPath.startsWith("entity.ravager.")) {
            return mobKind == VillagePeopleState.MobKind.RAVAGER;
        }
        if (soundPath.startsWith("entity.vex.")) {
            return mobKind == VillagePeopleState.MobKind.VEX;
        }
        if (soundPath.equals("item.crossbow.shoot")) {
            return mobKind == VillagePeopleState.MobKind.PILLAGER;
        }
        if (soundPath.startsWith("entity.allay.")) {
            return mobKind == VillagePeopleState.MobKind.ALLAY;
        }
        if (soundPath.startsWith("entity.cat.")) {
            return mobKind == VillagePeopleState.MobKind.CAT;
        }
        if (soundPath.startsWith("entity.llama.")) {
            return mobKind == VillagePeopleState.MobKind.LLAMA || mobKind == VillagePeopleState.MobKind.TRADER_LLAMA;
        }
        if (soundPath.startsWith("entity.copper_golem")) {
            return mobKind == VillagePeopleState.MobKind.COPPER_GOLEM;
        }
        return false;
    }

    public static void sample(int entityId, long gameTime, float partialTick, VillagePeopleState out) {
        Entry entry = ACTIVE.get(entityId);
        if (entry == null) {
            out.reaction = VillagePeopleState.ReactionKind.NONE;
            out.reactionProgress = 0.0F;
            out.reactionIntensity = 0.0F;
            return;
        }
        float elapsed = (gameTime - entry.startGameTime) + partialTick;
        if (elapsed < 0.0F || elapsed >= entry.durationTicks) {
            ACTIVE.remove(entityId);
            out.reaction = VillagePeopleState.ReactionKind.NONE;
            out.reactionProgress = 0.0F;
            out.reactionIntensity = 0.0F;
            return;
        }
        float progress = elapsed / entry.durationTicks;
        out.reaction = entry.kind;
        out.reactionProgress = progress;
        out.reactionIntensity = envelope(progress);
    }

    public static void clear() {
        ACTIVE.clear();
    }

    private static void pruneExpired(long gameTime) {
        Iterator<Map.Entry<Integer, Entry>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Entry e = it.next().getValue();
            long age = gameTime - e.startGameTime;
            if (age < 0 || age >= e.durationTicks) {
                it.remove();
            }
        }
    }
}
