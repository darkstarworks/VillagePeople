package com.darkstarworks.villagepeople.state;

import com.darkstarworks.villagepeople.animation.AnimationMath;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
//? if >=1.21.11 {
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.WoolCarpetBlock;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.equine.TraderLlama;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.golem.CopperGolemState;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.monster.illager.Evoker;
import net.minecraft.world.entity.monster.illager.Illusioner;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.monster.illager.SpellcasterIllager;
import net.minecraft.world.entity.monster.illager.Vindicator;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerDataHolder;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
//?} else {
/*import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.animal.horse.TraderLlama;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Illusioner;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
*///?}

/** Collect the details of a mob before it is drawn. */
public final class VillagePeopleStateExtractor {
    private VillagePeopleStateExtractor() {}

    //? if >=1.21.11 {
    public static void extract(LivingEntity entity, LivingEntityRenderState renderState, float partialTick) {
        VillagePeopleState vp = VillagePeopleStateHolder.of(renderState);
        // Ask the mob itself, as Minecraft fills in its own swing value too late for us.
        //? if >=26.4 {
        float attackAnim = entity.getSwingAnimation(partialTick);
        //?} else {
        /*float attackAnim = entity.getAttackAnim(partialTick);
        *///?}
        extractCommon(
                entity, vp, partialTick,
                renderState.ageInTicks,
                renderState.walkAnimationPos,
                renderState.walkAnimationSpeed,
                renderState.bodyRot,
                renderState.yRot,
                renderState.xRot,
                attackAnim
        );
    }
    //?} else {
    /*public static void extractLegacy(
            LivingEntity entity,
            VillagePeopleState vp,
            float partialTick,
            float ageInTicks,
            float walkPos,
            float walkSpeed,
            float bodyRot,
            float headYaw,
            float headPitch
    ) {
        extractCommon(
                entity, vp, partialTick, ageInTicks, walkPos, walkSpeed,
                bodyRot, headYaw, headPitch, entity.getAttackAnim(partialTick)
        );
    }
    *///?}

    private static void extractCommon(
            LivingEntity entity,
            VillagePeopleState vp,
            float partialTick,
            float ageInTicks,
            float walkPos,
            float walkSpeed,
            float bodyRot,
            float headYaw,
            float headPitch,
            float attackAnim
    ) {
        vp.reset();

        VillagePeopleState.MobKind kind = classifyMob(entity);
        if (kind == VillagePeopleState.MobKind.NONE) {
            return;
        }

        vp.mobKind = kind;
        vp.entitySeed = mixSeed(entity.getId());
        vp.ageInTicks = ageInTicks;
        vp.walkAnimationPos = walkPos;
        vp.walkAnimationSpeed = walkSpeed;
        vp.headYaw = headYaw;
        vp.headPitch = headPitch;
        vp.attackAnim = attackAnim;
        vp.mainArmRight = entity.getMainArm() != HumanoidArm.LEFT;
        vp.ticksUsingItem = entity.isUsingItem() ? entity.getTicksUsingItem() + partialTick : 0.0F;
        vp.holdingItem = !entity.getMainHandItem().isEmpty();

        vp.sleeping = entity.isSleeping();
        vp.passenger = entity.isPassenger();
        vp.vehicleKind = classifyVehicle(entity.getVehicle());
        vp.inWater = entity.isInWater();
        vp.underWater = entity.isUnderWater();
        vp.swimming = entity.isSwimming();
        vp.baby = entity.isBaby();
        vp.wearsHeadItem = !entity.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
        vp.wearsChestItem = !entity.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        vp.followArmorPose = kind == VillagePeopleState.MobKind.ZOMBIE_VILLAGER
                && (vp.wearsHeadItem || vp.wearsChestItem
                || !entity.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
                || !entity.getItemBySlot(EquipmentSlot.FEET).isEmpty());
        //? if <26.1 {
        /*vp.shrunkAdult = vp.followArmorPose && vp.baby;
        *///?}

        vp.hurtTime = entity.hurtTime;
        vp.hurtProgress = entity.hurtTime > 0
                ? AnimationMath.clamp01((entity.hurtTime - partialTick) / 10.0F)
                : 0.0F;

        Vec3 delta = entity.getDeltaMovement();
        vp.horizontalSpeed = (float) delta.horizontalDistance();

        if (entity instanceof Mob mob) {
            vp.aggressive = mob.isAggressive();
        }
        if (entity instanceof IronGolem golem) {
            int atk = golem.getAttackAnimationTick();
            vp.attackTicksRemaining = atk > 0 ? Math.max(0.0F, atk - partialTick) : 0.0F;
            vp.offerFlowerTick = golem.getOfferFlowerTick();
        }
        if (entity instanceof Witch witch) {
            vp.drinkingPotion = witch.isDrinkingPotion();
        }
        if (entity instanceof AbstractIllager illager) {
            vp.illagerArmPose = mapIllagerArmPose(illager.getArmPose());
        }
        if (entity instanceof SpellcasterIllager spellcaster) {
            vp.castingSpell = spellcaster.isCastingSpell();
        }
        if (entity instanceof SnowGolem snowGolem) {
            vp.hasPumpkin = snowGolem.hasPumpkin();
        }
        if (entity instanceof Ravager ravager) {
            int atk = ravager.getAttackTick();
            int stun = ravager.getStunnedTick();
            int roar = ravager.getRoarTick();
            vp.ravagerAttackTick = atk > 0 ? Math.max(0.0F, atk - partialTick) : 0.0F;
            vp.ravagerStunnedTick = stun > 0 ? Math.max(0.0F, stun - partialTick) : 0.0F;
            vp.ravagerRoarTick = roar > 0 ? Math.max(0.0F, roar - partialTick) : 0.0F;
        }
        if (entity instanceof Vex vex) {
            vp.vexCharging = vex.isCharging();
        }
        if (entity instanceof Allay allay) {
            vp.allayDancing = allay.isDancing();
            vp.allaySpinning = allay.isSpinning();
            vp.allaySpinningProgress = allay.getSpinningProgress(partialTick);
            vp.allayHoldingProgress = allay.getHoldingItemAnimationProgress(partialTick);
            vp.holdingItem = allay.hasItemInHand();
        }
        //? if >=1.21.11 {
        if (entity instanceof CopperGolem copperGolem) {
            vp.copperOxidation = mapCopperOxidation(copperGolem.getWeatherState());
            vp.copperAction = mapCopperAction(copperGolem.getState());
            vp.copperIdleSpinning = copperGolem.getIdleAnimationState().isStarted();
            vp.holdingItem = !copperGolem.getMainHandItem().isEmpty() || !copperGolem.getOffhandItem().isEmpty();
        }
        //?}
        if (entity instanceof Cat cat) {
            //? if >=1.21.11 {
            vp.catVariant = cat.getVariant().unwrapKey()
                    .map(k -> k.identifier().getPath())
                    .orElse("tabby");
            //?} else {
            /*vp.catVariant = cat.getVariant().unwrapKey()
                    .map(k -> k.location().getPath())
                    .orElse("tabby");
            *///?}
            DyeColor collar = cat.isTame() ? cat.getCollarColor() : null;
            vp.catCollarColor = collar != null ? collar.getName() : null;
            vp.catSitting = cat.isInSittingPose();
            vp.catCrouching = cat.isCrouching();
            vp.catSprinting = cat.isSprinting();
            vp.catLieDownAmount = cat.getLieDownAmount(partialTick);
            vp.catLieDownTailAmount = cat.getLieDownAmountTail(partialTick);
            vp.catRelaxAmount = cat.getRelaxStateOneAmount(partialTick);
        }
        if (entity instanceof Llama llama && !(entity instanceof TraderLlama)) {
            vp.llamaHasChest = !llama.isBaby() && llama.hasChest();
            //? if >=1.21.11 {
            ItemStack bodyArmor = llama.getBodyArmorItem();
            if (!bodyArmor.isEmpty() && bodyArmor.getItem() instanceof BlockItem blockItem
                    && blockItem.getBlock() instanceof WoolCarpetBlock carpet) {
                vp.llamaCarpetColor = carpet.getColor().getName();
            }
            //?} else {
            /*DyeColor swag = llama.getSwag();
            vp.llamaCarpetColor = swag != null ? swag.getName() : null;
            *///?}
        }

        extractBiome(entity, vp);
        extractVillagerFields(entity, vp);
        extractEyeTracking(entity, bodyRot, headYaw, headPitch, partialTick, vp);
        if (entity.level() != null && com.darkstarworks.villagepeople.VillagePeople.config().enableSoundReactions) {
            ClientReactionTracker.sample(entity.getId(), entity.level().getGameTime(), partialTick, vp);
        }
    }

    public static VillagePeopleState.MobKind classifyMob(LivingEntity entity) {
        if (entity instanceof Villager) {
            return VillagePeopleState.MobKind.VILLAGER;
        }
        if (entity instanceof ZombieVillager) {
            return VillagePeopleState.MobKind.ZOMBIE_VILLAGER;
        }
        if (entity instanceof WanderingTrader) {
            return VillagePeopleState.MobKind.WANDERING_TRADER;
        }
        if (entity instanceof TraderLlama) {
            return VillagePeopleState.MobKind.TRADER_LLAMA;
        }
        if (entity instanceof Llama) {
            return VillagePeopleState.MobKind.LLAMA;
        }
        if (entity instanceof IronGolem) {
            return VillagePeopleState.MobKind.IRON_GOLEM;
        }
        //? if >=1.21.11 {
        if (entity instanceof CopperGolem) {
            return VillagePeopleState.MobKind.COPPER_GOLEM;
        }
        //?}
        if (entity instanceof Cat) {
            return VillagePeopleState.MobKind.CAT;
        }
        if (entity instanceof Witch) {
            return VillagePeopleState.MobKind.WITCH;
        }
        if (entity instanceof Pillager) {
            return VillagePeopleState.MobKind.PILLAGER;
        }
        if (entity instanceof Vindicator) {
            return VillagePeopleState.MobKind.VINDICATOR;
        }
        if (entity instanceof Evoker) {
            return VillagePeopleState.MobKind.EVOKER;
        }
        if (entity instanceof Illusioner) {
            return VillagePeopleState.MobKind.ILLUSIONER;
        }
        if (entity instanceof SnowGolem) {
            return VillagePeopleState.MobKind.SNOW_GOLEM;
        }
        if (entity instanceof Ravager) {
            return VillagePeopleState.MobKind.RAVAGER;
        }
        if (entity instanceof Vex) {
            return VillagePeopleState.MobKind.VEX;
        }
        if (entity instanceof Allay) {
            return VillagePeopleState.MobKind.ALLAY;
        }
        return VillagePeopleState.MobKind.NONE;
    }

    private static VillagePeopleState.IllagerArmPose mapIllagerArmPose(AbstractIllager.IllagerArmPose pose) {
        if (pose == null) {
            return VillagePeopleState.IllagerArmPose.CROSSED;
        }
        return switch (pose) {
            case CROSSED -> VillagePeopleState.IllagerArmPose.CROSSED;
            case ATTACKING -> VillagePeopleState.IllagerArmPose.ATTACKING;
            case SPELLCASTING -> VillagePeopleState.IllagerArmPose.SPELLCASTING;
            case BOW_AND_ARROW -> VillagePeopleState.IllagerArmPose.BOW_AND_ARROW;
            case CROSSBOW_HOLD -> VillagePeopleState.IllagerArmPose.CROSSBOW_HOLD;
            case CROSSBOW_CHARGE -> VillagePeopleState.IllagerArmPose.CROSSBOW_CHARGE;
            case CELEBRATING -> VillagePeopleState.IllagerArmPose.CELEBRATING;
            case NEUTRAL -> VillagePeopleState.IllagerArmPose.NEUTRAL;
        };
    }

    //? if >=1.21.11 {
    private static VillagePeopleState.CopperOxidation mapCopperOxidation(WeatheringCopper.WeatherState weatherState) {
        if (weatherState == null) {
            return VillagePeopleState.CopperOxidation.UNAFFECTED;
        }
        return switch (weatherState) {
            case UNAFFECTED -> VillagePeopleState.CopperOxidation.UNAFFECTED;
            case EXPOSED -> VillagePeopleState.CopperOxidation.EXPOSED;
            case WEATHERED -> VillagePeopleState.CopperOxidation.WEATHERED;
            case OXIDIZED -> VillagePeopleState.CopperOxidation.OXIDIZED;
        };
    }

    private static VillagePeopleState.CopperAction mapCopperAction(CopperGolemState state) {
        if (state == null) {
            return VillagePeopleState.CopperAction.IDLE;
        }
        return switch (state) {
            case IDLE -> VillagePeopleState.CopperAction.IDLE;
            case GETTING_ITEM -> VillagePeopleState.CopperAction.GETTING_ITEM;
            case GETTING_NO_ITEM -> VillagePeopleState.CopperAction.GETTING_NO_ITEM;
            case DROPPING_ITEM -> VillagePeopleState.CopperAction.DROPPING_ITEM;
            case DROPPING_NO_ITEM -> VillagePeopleState.CopperAction.DROPPING_NO_ITEM;
        };
    }
    //?}

    private static VillagePeopleState.VehicleKind classifyVehicle(Entity vehicle) {
        if (vehicle == null) {
            return VillagePeopleState.VehicleKind.NONE;
        }
        //? if >=1.21.11 {
        if (vehicle instanceof AbstractBoat) {
            return VillagePeopleState.VehicleKind.BOAT;
        }
        //?} else {
        /*if (vehicle instanceof Boat) {
            return VillagePeopleState.VehicleKind.BOAT;
        }
        *///?}
        if (vehicle instanceof AbstractMinecart) {
            return VillagePeopleState.VehicleKind.MINECART;
        }
        return VillagePeopleState.VehicleKind.MOUNT;
    }

    private static void extractBiome(LivingEntity entity, VillagePeopleState vp) {
        if (entity.level() == null) {
            return;
        }
        Holder<Biome> biomeHolder = entity.level().getBiome(entity.blockPosition());
        //? if >=1.21.11 {
        String path = biomeHolder.unwrapKey()
                .map(k -> k.identifier().getPath())
                .orElse("plains");
        //?} else {
        /*String path = biomeHolder.unwrapKey()
                .map(k -> k.location().getPath())
                .orElse("plains");
        *///?}
        vp.biomePath = path;
        vp.biomeVariant = resolveBiomeVariant(biomeHolder, path);
    }

    private static String resolveBiomeVariant(Holder<Biome> biomeHolder, String biomePath) {
        if ("ice_caves".equals(biomePath) || biomePath.contains("ice_caves")) {
            return "ice_caves";
        }
        //? if >=1.21.11 {
        ResourceKey<VillagerType> mapped = VillagerType.byBiome(biomeHolder);
        return mapped.identifier().getPath();
        //?} else {
        /*VillagerType mapped = VillagerType.byBiome(biomeHolder);
        ResourceLocation key = BuiltInRegistries.VILLAGER_TYPE.getKey(mapped);
        return key != null ? key.getPath() : "plains";
        *///?}
    }

    private static void extractVillagerFields(LivingEntity entity, VillagePeopleState vp) {
        if (entity instanceof AbstractVillager abstractVillager) {
            vp.unhappy = abstractVillager.getUnhappyCounter() > 0;
            vp.trading = abstractVillager.isTrading()
                    || ClientTradingTracker.isTradingWith(Minecraft.getInstance(), abstractVillager);
            vp.panicking = vp.hurtTime > 0 || (!vp.passenger && !vp.sleeping && vp.horizontalSpeed > 0.115F);
        }
        if (entity instanceof ZombieVillager zombieVillager) {
            vp.converting = zombieVillager.isConverting();
        }
        if (entity instanceof VillagerDataHolder holder) {
            VillagerData data = holder.getVillagerData();
            if (data != null) {
                //? if >=1.21.11 {
                vp.villagerType = data.type().unwrapKey()
                        .map(k -> k.identifier().getPath())
                        .orElse("plains");
                vp.profession = data.profession().unwrapKey()
                        .map(k -> k.identifier().getPath())
                        .orElse("none");
                vp.professionLevel = data.level();
                //?} else {
                /*ResourceLocation typeKey = BuiltInRegistries.VILLAGER_TYPE.getKey(data.getType());
                ResourceLocation profKey = BuiltInRegistries.VILLAGER_PROFESSION.getKey(data.getProfession());
                vp.villagerType = typeKey != null ? typeKey.getPath() : "plains";
                vp.profession = profKey != null ? profKey.getPath() : "none";
                vp.professionLevel = data.getLevel();
                *///?}
            }
        }
        if (vp.isIceCaves() && (vp.mobKind == VillagePeopleState.MobKind.VILLAGER
                || vp.mobKind == VillagePeopleState.MobKind.ZOMBIE_VILLAGER)) {
            vp.villagerType = "ice_caves";
        }
    }

    private static void extractEyeTracking(
            LivingEntity entity,
            float bodyRot,
            float headYaw,
            float headPitch,
            float partialTick,
            VillagePeopleState vp
    ) {
        if (vp.sleeping) {
            vp.eyeTargetX = 0.0F;
            vp.eyeTargetY = 0.0F;
            return;
        }

        float yawLead = AnimationMath.clamp(headYaw / 48.0F, -1.0F, 1.0F) * 0.55F;
        float pitchLead = AnimationMath.clamp(headPitch / 45.0F, -1.0F, 1.0F) * 0.65F;

        float cameraBiasX = 0.0F;
        float cameraBiasY = 0.0F;
        Minecraft mc = Minecraft.getInstance();
        Entity camera = mc != null ? mc.getCameraEntity() : null;
        if (camera != null && camera != entity) {
            Vec3 entityEyes = entity.getEyePosition(partialTick);
            Vec3 cameraEyes = camera.getEyePosition(partialTick);
            Vec3 diff = cameraEyes.subtract(entityEyes);
            double distSq = diff.lengthSqr();
            if (distSq > 0.01 && distSq < 100.0) {
                double horiz = Math.sqrt(diff.x * diff.x + diff.z * diff.z);
                float targetYaw = (float) (Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0);
                float headWorldYaw = bodyRot + headYaw;
                float relYaw = AnimationMath.wrapDegrees(targetYaw - headWorldYaw);
                float targetPitch = (float) (-Math.toDegrees(Math.atan2(diff.y, horiz)));
                float relPitch = targetPitch - headPitch;

                float distWeight = 1.0F - AnimationMath.clamp01((float) ((Math.sqrt(distSq) - 4.0) / 6.0));
                float coneWeight = 1.0F - AnimationMath.clamp01((Math.abs(relYaw) - 35.0F) / 45.0F);
                float weight = distWeight * coneWeight * 0.65F;

                cameraBiasX = AnimationMath.clamp(relYaw / 38.0F, -1.0F, 1.0F) * weight;
                cameraBiasY = AnimationMath.clamp(relPitch / 36.0F, -1.0F, 1.0F) * weight;
            }
        }

        vp.eyeTargetX = AnimationMath.clamp(yawLead + cameraBiasX, -1.0F, 1.0F);
        vp.eyeTargetY = AnimationMath.clamp(pitchLead + cameraBiasY, -1.0F, 1.0F);
    }

    private static int mixSeed(int id) {
        int x = id ^ 0x517CC1B7;
        x = ((x >>> 16) ^ x) * 0x45D9F3B;
        x = ((x >>> 16) ^ x) * 0x45D9F3B;
        return (x >>> 16) ^ x;
    }
}
