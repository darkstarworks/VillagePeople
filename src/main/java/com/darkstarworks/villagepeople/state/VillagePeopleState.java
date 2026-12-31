package com.darkstarworks.villagepeople.state;

/** Hold everything the animations need to know about one mob. */
public final class VillagePeopleState {
    public enum MobKind {
        NONE,
        VILLAGER,
        ZOMBIE_VILLAGER,
        WANDERING_TRADER,
        TRADER_LLAMA,
        IRON_GOLEM,
        WITCH,
        PILLAGER,
        VINDICATOR,
        EVOKER,
        SNOW_GOLEM,
        RAVAGER,
        VEX,
        ALLAY,
        ILLUSIONER,
        COPPER_GOLEM,
        CAT,
        LLAMA
    }

    public enum CopperOxidation {
        UNAFFECTED,
        EXPOSED,
        WEATHERED,
        OXIDIZED;

        public String slug() {
            return switch (this) {
                case UNAFFECTED -> "unaffected";
                case EXPOSED -> "exposed";
                case WEATHERED -> "weathered";
                case OXIDIZED -> "oxidized";
            };
        }

        public float speedScale() {
            return switch (this) {
                case UNAFFECTED -> 1.00F;
                case EXPOSED -> 0.88F;
                case WEATHERED -> 0.74F;
                case OXIDIZED -> 0.60F;
            };
        }
    }

    public enum CopperAction {
        IDLE,
        GETTING_ITEM,
        GETTING_NO_ITEM,
        DROPPING_ITEM,
        DROPPING_NO_ITEM
    }

    public enum IllagerArmPose {
        CROSSED,
        ATTACKING,
        SPELLCASTING,
        BOW_AND_ARROW,
        CROSSBOW_HOLD,
        CROSSBOW_CHARGE,
        CELEBRATING,
        NEUTRAL
    }

    public enum VehicleKind {
        NONE,
        BOAT,
        MINECART,
        MOUNT
    }

    public enum ReactionKind {
        NONE,
        HAPPY,
        ANNOYED,
        CURIOUS,
        TALKING,
        WORKING,
        STARTLED
    }

    public MobKind mobKind = MobKind.NONE;
    public int entitySeed;

    public float ageInTicks;
    public float walkAnimationPos;
    public float walkAnimationSpeed;
    public float headYaw;
    public float headPitch;
    public float attackTicksRemaining;
    public int offerFlowerTick;
    public float attackAnim;
    public float ticksUsingItem;
    public boolean mainArmRight = true;
    public IllagerArmPose illagerArmPose = IllagerArmPose.CROSSED;
    public boolean drinkingPotion;
    public boolean holdingItem;
    public boolean castingSpell;
    public boolean hasPumpkin = true;
    public float ravagerAttackTick;
    public float ravagerStunnedTick;
    public float ravagerRoarTick;
    public boolean vexCharging;
    public boolean allayDancing;
    public boolean allaySpinning;
    public float allaySpinningProgress;
    public float allayHoldingProgress;

    public CopperOxidation copperOxidation = CopperOxidation.UNAFFECTED;
    public CopperAction copperAction = CopperAction.IDLE;
    public boolean copperIdleSpinning;

    public String catVariant = "tabby";
    public String catCollarColor;
    public boolean catSitting;
    public boolean catCrouching;
    public boolean catSprinting;
    public float catLieDownAmount;
    public float catLieDownTailAmount;
    public float catRelaxAmount;

    public boolean llamaHasChest;
    public String llamaCarpetColor;

    public boolean sleeping;
    public boolean passenger;
    public VehicleKind vehicleKind = VehicleKind.NONE;
    public boolean inWater;
    public boolean underWater;
    public boolean swimming;
    public boolean baby;
    public boolean wearsHeadItem;
    public boolean wearsChestItem;
    /** Follow {@link #armorPose} instead of our own body animation. */
    public boolean followArmorPose;
    /** Draw this baby as a shrunken adult, because that is how old versions shape its armor. */
    public boolean shrunkAdult;
    /** Six values (x, y, z, pitch, yaw, roll) for each part the armor covers. */
    public final float[] armorPose = new float[36];

    public String biomePath = "plains";
    public String biomeVariant = "plains";
    public String villagerType = "plains";
    public String profession = "none";
    public int professionLevel = 1;

    public int hurtTime;
    public float hurtProgress;
    public boolean panicking;
    public boolean unhappy;
    public boolean trading;
    public boolean converting;
    public boolean aggressive;
    public float horizontalSpeed;

    public float eyeTargetX;
    public float eyeTargetY;
    public ReactionKind reaction = ReactionKind.NONE;
    public float reactionProgress;
    public float reactionIntensity;

    public void reset() {
        this.mobKind = MobKind.NONE;
        this.entitySeed = 0;
        this.ageInTicks = 0.0F;
        this.walkAnimationPos = 0.0F;
        this.walkAnimationSpeed = 0.0F;
        this.headYaw = 0.0F;
        this.headPitch = 0.0F;
        this.attackTicksRemaining = 0.0F;
        this.offerFlowerTick = 0;
        this.attackAnim = 0.0F;
        this.ticksUsingItem = 0.0F;
        this.mainArmRight = true;
        this.illagerArmPose = IllagerArmPose.CROSSED;
        this.drinkingPotion = false;
        this.holdingItem = false;
        this.castingSpell = false;
        this.hasPumpkin = true;
        this.ravagerAttackTick = 0.0F;
        this.ravagerStunnedTick = 0.0F;
        this.ravagerRoarTick = 0.0F;
        this.vexCharging = false;
        this.allayDancing = false;
        this.allaySpinning = false;
        this.allaySpinningProgress = 0.0F;
        this.allayHoldingProgress = 0.0F;
        this.copperOxidation = CopperOxidation.UNAFFECTED;
        this.copperAction = CopperAction.IDLE;
        this.copperIdleSpinning = false;
        this.catVariant = "tabby";
        this.catCollarColor = null;
        this.catSitting = false;
        this.catCrouching = false;
        this.catSprinting = false;
        this.catLieDownAmount = 0.0F;
        this.catLieDownTailAmount = 0.0F;
        this.catRelaxAmount = 0.0F;
        this.llamaHasChest = false;
        this.llamaCarpetColor = null;
        this.sleeping = false;
        this.passenger = false;
        this.vehicleKind = VehicleKind.NONE;
        this.inWater = false;
        this.underWater = false;
        this.swimming = false;
        this.baby = false;
        this.wearsHeadItem = false;
        this.wearsChestItem = false;
        this.followArmorPose = false;
        this.shrunkAdult = false;
        this.biomePath = "plains";
        this.biomeVariant = "plains";
        this.villagerType = "plains";
        this.profession = "none";
        this.professionLevel = 1;
        this.hurtTime = 0;
        this.hurtProgress = 0.0F;
        this.panicking = false;
        this.unhappy = false;
        this.trading = false;
        this.converting = false;
        this.aggressive = false;
        this.horizontalSpeed = 0.0F;
        this.eyeTargetX = 0.0F;
        this.eyeTargetY = 0.0F;
        this.reaction = ReactionKind.NONE;
        this.reactionProgress = 0.0F;
        this.reactionIntensity = 0.0F;
    }

    public boolean isIceCaves() {
        return "ice_caves".equals(biomeVariant);
    }

    public boolean hasProfessionGear() {
        return !"none".equals(profession) && !"nitwit".equals(profession);
    }

    public boolean isNitwit() {
        return "nitwit".equals(profession);
    }
}
