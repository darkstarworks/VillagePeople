package com.darkstarworks.villagepeople;

import com.darkstarworks.villagepeople.animation.CatAnimator;
import com.darkstarworks.villagepeople.animation.CopperGolemAnimator;
import com.darkstarworks.villagepeople.animation.FaceAnimationHelper;
import com.darkstarworks.villagepeople.animation.HumanoidBodyAnimator;
import com.darkstarworks.villagepeople.animation.IllagerAnimator;
import com.darkstarworks.villagepeople.animation.IronGolemAnimator;
import com.darkstarworks.villagepeople.animation.RavagerAnimator;
import com.darkstarworks.villagepeople.animation.SnowGolemAnimator;
import com.darkstarworks.villagepeople.animation.SpiritAnimator;
import com.darkstarworks.villagepeople.animation.TraderLlamaAnimator;
import com.darkstarworks.villagepeople.model.BakedMobModel;
import com.darkstarworks.villagepeople.model.MobModelDefinition;
import com.darkstarworks.villagepeople.model.VillagePeopleModel;
import com.darkstarworks.villagepeople.state.ClientReactionTracker;
import com.darkstarworks.villagepeople.state.VillagePeopleState;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.model.geom.ModelPart;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies clean-room procedural animations across all 5 v1 mobs and gameplay states
 * (boat/minecart seating, swimming flutter-kicks, walking/panic lean, zombie curing,
 * trader backpack/lantern sway, trader llama quadruped gait & clamped baby eyebrows,
 * and iron golem attack slam & poppy offering).
 */
class AnimatorBehaviorTest {

    @Test
    void villagerBoatAndMinecartSeatingFoldLegsForward() throws Exception {
        VillagePeopleModel<VillagePeopleState> model = loadModel("villager/adult", HumanoidBodyAnimator.VILLAGER_STATE);

        VillagePeopleState boatState = new VillagePeopleState();
        boatState.passenger = true;
        boatState.vehicleKind = VillagePeopleState.VehicleKind.BOAT;
        boatState.ageInTicks = 15.0F;
        model.setupAnim(boatState);

        ModelPart rightLeg = model.bone("right_leg");
        ModelPart leftLeg = model.bone("left_leg");
        assertNotNull(rightLeg);
        assertNotNull(leftLeg);
        assertTrue(rightLeg.xRot < -1.15F, "Boat right leg should fold forward, got " + rightLeg.xRot);
        assertTrue(leftLeg.xRot < -1.15F, "Boat left leg should fold forward, got " + leftLeg.xRot);
        assertTrue(rightLeg.yRot > 0.1F, "Boat right leg should splay outward");
        assertTrue(leftLeg.yRot < -0.1F, "Boat left leg should splay outward");

        VillagePeopleState cartState = new VillagePeopleState();
        cartState.passenger = true;
        cartState.vehicleKind = VillagePeopleState.VehicleKind.MINECART;
        cartState.ageInTicks = 15.0F;
        model.setupAnim(cartState);
        assertTrue(rightLeg.xRot < -1.10F, "Minecart right leg should fold forward");
        assertTrue(Math.abs(rightLeg.yRot) < 0.22F, "Minecart leg splay should be narrower than boat");
        assertTrue(rightLeg.yScale < 0.85F && leftLeg.yScale < 0.85F, "Minecart seated legs should tuck cleanly inside cart walls");
    }

    @Test
    void villagerSwimmingAlternatesFlutterKicksAndBobs() throws Exception {
        VillagePeopleModel<VillagePeopleState> model = loadModel("villager/adult", HumanoidBodyAnimator.VILLAGER_STATE);
        VillagePeopleState state = new VillagePeopleState();
        state.inWater = true;
        state.walkAnimationSpeed = 0.6F;

        ModelPart rightLeg = model.bone("right_leg");
        ModelPart leftLeg = model.bone("left_leg");
        assertNotNull(rightLeg);
        assertNotNull(leftLeg);

        boolean sawRightAhead = false;
        boolean sawLeftAhead = false;
        for (int t = 0; t < 40; t++) {
            state.ageInTicks = t * 0.5F;
            model.setupAnim(state);
            if (rightLeg.xRot > leftLeg.xRot + 0.15F) sawRightAhead = true;
            if (leftLeg.xRot > rightLeg.xRot + 0.15F) sawLeftAhead = true;
        }
        assertTrue(sawRightAhead && sawLeftAhead, "Swimming legs must alternate in flutter-kick cadence");
    }

    @Test
    void villagerWalkingLeansForwardAndZombieOutstretchesArms() throws Exception {
        VillagePeopleModel<VillagePeopleState> villager = loadModel("villager/adult", HumanoidBodyAnimator.VILLAGER_STATE);
        VillagePeopleState walk = new VillagePeopleState();
        walk.walkAnimationPos = 4.0F;
        walk.walkAnimationSpeed = 0.85F;
        walk.panicking = true;
        walk.ageInTicks = 25.0F;
        villager.setupAnim(walk);

        ModelPart upperBody = villager.bone("upper_body");
        assertNotNull(upperBody);
        assertTrue(upperBody.xRot > 0.15F, "Panicked walking villager should lean forward, got " + upperBody.xRot);

        VillagePeopleModel<VillagePeopleState> zombie = loadModel("zombie_villager/adult", HumanoidBodyAnimator.ZOMBIE_VILLAGER_STATE);
        VillagePeopleState zState = new VillagePeopleState();
        zState.mobKind = VillagePeopleState.MobKind.ZOMBIE_VILLAGER;
        zState.converting = true;
        zState.aggressive = true;
        zState.ageInTicks = 30.0F;
        zombie.setupAnim(zState);

        ModelPart rArm = zombie.bone("right_arm");
        ModelPart lArm = zombie.bone("left_arm");
        assertNotNull(rArm);
        assertNotNull(lArm);
        assertTrue(rArm.xRot < -1.2F, "Zombie right arm must extend forward");
        assertTrue(lArm.xRot < -1.2F, "Zombie left arm must extend forward");
    }

    @Test
    void wanderingTraderCloakAndLanternAnimateDuringWalk() throws Exception {
        VillagePeopleModel<VillagePeopleState> trader = loadModel("wandering_trader/default", HumanoidBodyAnimator.WANDERING_TRADER_STATE);
        VillagePeopleState walk = new VillagePeopleState();
        walk.walkAnimationPos = 2.0F;
        walk.walkAnimationSpeed = 0.9F;
        walk.ageInTicks = 12.0F;
        trader.setupAnim(walk);

        ModelPart cloak = trader.bone("cloak");
        ModelPart lantern = trader.bone("lantern");
        assertNotNull(cloak);
        assertNotNull(lantern);
        assertTrue(cloak.xRot > 0.2F, "Walking cloak should trail backward");
        assertTrue(Math.abs(lantern.xRot) > 0.01F || Math.abs(lantern.zRot) > 0.01F, "Lantern should swing during walk");
    }

    @Test
    void traderLlamaQuadrupedGaitAndBabyClampedBrows() throws Exception {
        VillagePeopleModel<VillagePeopleState> adult = loadModel("trader_llama/adult", TraderLlamaAnimator.STATE);
        VillagePeopleState walk = new VillagePeopleState();
        walk.walkAnimationPos = 0.0F;
        walk.walkAnimationSpeed = 0.8F;
        walk.ageInTicks = 10.0F;
        adult.setupAnim(walk);

        ModelPart rf = adult.bone("right_front_leg");
        ModelPart lh = adult.bone("left_hind_leg");
        ModelPart lf = adult.bone("left_front_leg");
        ModelPart rh = adult.bone("right_hind_leg");
        assertNotNull(rf);
        assertNotNull(lh);
        assertNotNull(lf);
        assertNotNull(rh);
        assertEquals(rf.xRot, lh.xRot, 1e-4F, "Diagonal legs (RF & LH) should move in phase");
        assertEquals(lf.xRot, rh.xRot, 1e-4F, "Diagonal legs (LF & RH) should move in phase");
        assertTrue(rf.xRot * lf.xRot < 0.0F, "Front legs should swing in opposite directions");

        VillagePeopleModel<VillagePeopleState> baby = loadModel("trader_llama/baby", TraderLlamaAnimator.STATE);
        ModelPart babyBrow = baby.bone("left_eyebrow");
        assertNotNull(babyBrow);
        baby.resetAllBones();
        float restY = babyBrow.y;

        VillagePeopleState hurtBaby = new VillagePeopleState();
        hurtBaby.baby = true;
        hurtBaby.hurtProgress = 1.0F;
        baby.setupAnim(hurtBaby);
        float dy = babyBrow.y - restY;
        assertTrue(dy >= FaceAnimationHelper.BrowLimits.LLAMA_BABY.minY() - 1e-4F);
        assertTrue(dy <= FaceAnimationHelper.BrowLimits.LLAMA_BABY.maxY() + 1e-4F);
    }

    @Test
    void ironGolemAttackSlamAndFlowerOfferAndEmissiveBlink() throws Exception {
        VillagePeopleModel<VillagePeopleState> golem = loadModel("iron_golem/default", IronGolemAnimator.STATE);

        // Attack slam
        VillagePeopleState atk = new VillagePeopleState();
        atk.attackTicksRemaining = 5.0F;
        atk.ageInTicks = 20.0F;
        golem.setupAnim(atk);
        ModelPart rArm = golem.bone("right_arm");
        ModelPart lArm = golem.bone("left_arm");
        assertNotNull(rArm);
        assertNotNull(lArm);
        assertTrue(rArm.xRot < -1.0F && lArm.xRot < -1.0F, "Attack slam should raise both arms");

        // Flower offering
        VillagePeopleState flower = new VillagePeopleState();
        flower.offerFlowerTick = 120;
        flower.ageInTicks = 20.0F;
        golem.setupAnim(flower);
        assertTrue(rArm.xRot < -0.6F, "Flower offering should lift right arm");
        assertTrue(lArm.xRot > -0.25F, "Flower offering should keep left arm relaxed");

        // Sleeping/closed eyes hide emissive_eyes cleanly
        VillagePeopleState closed = new VillagePeopleState();
        closed.sleeping = true;
        golem.setupAnim(closed);
        ModelPart emEyes = golem.bone("emissive_eyes");
        assertNotNull(emEyes);
        assertFalse(emEyes.visible, "Closed eyelids must hide emissive eyes cleanly");
    }

    @Test
    void disablingFaceAnimationsKeepsEyelidsOpenAndPupilsVisible() throws Exception {
        VillagePeopleModel<VillagePeopleState> villager = loadModel("villager/adult", HumanoidBodyAnimator.VILLAGER_STATE);
        VillagePeopleModel<VillagePeopleState> golem = loadModel("iron_golem/default", IronGolemAnimator.STATE);
        boolean prev = VillagePeople.config().enableFaceAnimations;
        try {
            VillagePeople.config().enableFaceAnimations = false;
            VillagePeopleState state = new VillagePeopleState();
            state.ageInTicks = 10.0F;

            villager.setupAnim(state);
            assertFalse(villager.bone("left_eyelid").visible, "Left eyelid must remain hidden when face animations are disabled");
            assertFalse(villager.bone("right_eyelid").visible, "Right eyelid must remain hidden when face animations are disabled");
            assertTrue(villager.bone("left_pupil").visible, "Left pupil must remain visible when face animations are disabled");
            assertTrue(villager.bone("right_pupil").visible, "Right pupil must remain visible when face animations are disabled");

            golem.setupAnim(state);
            assertFalse(golem.bone("left_eyelid").visible, "Iron Golem left eyelid must stay open when face animations are disabled");
            assertTrue(golem.bone("emissive_eyes").visible, "Iron Golem emissive eyes must remain visible when face animations are disabled");
        } finally {
            VillagePeople.config().enableFaceAnimations = prev;
        }
    }

    @Test
    void witchHatSwaysAndNoseTwitchesWhileDrinkingPotion() throws Exception {
        VillagePeopleModel<VillagePeopleState> witch = loadModel("witch/default", HumanoidBodyAnimator.WITCH_STATE);
        VillagePeopleState state = new VillagePeopleState();
        state.mobKind = VillagePeopleState.MobKind.WITCH;
        state.drinkingPotion = true;
        state.holdingItem = true;
        state.ageInTicks = 18.0F;
        state.walkAnimationPos = 3.0F;
        state.walkAnimationSpeed = 0.7F;

        witch.setupAnim(state);
        ModelPart nose = witch.bone("nose");
        ModelPart hat = witch.bone("hat");
        assertNotNull(nose);
        assertNotNull(hat);
        assertTrue(nose.xRot < -0.15F, "Drinking witch nose should lift/twitch upward, got " + nose.xRot);
        assertNotEquals(0.0F, hat.xRot, "Witch crooked hat should animate dynamically");
        assertNotNull(witch.bone("emissive_potions"), "Witch model must expose emissive_potions bone");
    }

    @Test
    void illagerDualArmModesAndEvokerSpellcastingWorkCleanly() throws Exception {
        // Vindicator calm crossed vs hostile axe raise
        VillagePeopleModel<VillagePeopleState> vindicator = loadModel("vindicator/default", IllagerAnimator.STATE);
        VillagePeopleState calm = new VillagePeopleState();
        calm.mobKind = VillagePeopleState.MobKind.VINDICATOR;
        calm.illagerArmPose = VillagePeopleState.IllagerArmPose.CROSSED;
        vindicator.setupAnim(calm);
        assertTrue(vindicator.bone("arms").visible, "Calm vindicator should show crossed arms");
        assertFalse(vindicator.bone("right_arm").visible, "Calm vindicator should hide open right_arm");

        VillagePeopleState attacking = new VillagePeopleState();
        attacking.mobKind = VillagePeopleState.MobKind.VINDICATOR;
        attacking.illagerArmPose = VillagePeopleState.IllagerArmPose.ATTACKING;
        attacking.aggressive = true;
        attacking.attackAnim = 0.0F;
        vindicator.setupAnim(attacking);
        assertFalse(vindicator.bone("arms").visible, "Attacking vindicator should hide crossed arms");
        assertTrue(vindicator.bone("right_arm").visible, "Attacking vindicator should show open right_arm");
        assertTrue(vindicator.bone("right_arm").xRot < -1.5F, "Attacking vindicator should raise axe arm high");

        // Pillager crossbow charging
        VillagePeopleModel<VillagePeopleState> pillager = loadModel("pillager/default", IllagerAnimator.STATE);
        VillagePeopleState charging = new VillagePeopleState();
        charging.mobKind = VillagePeopleState.MobKind.PILLAGER;
        charging.illagerArmPose = VillagePeopleState.IllagerArmPose.CROSSBOW_CHARGE;
        charging.ticksUsingItem = 15.0F;
        pillager.setupAnim(charging);
        assertFalse(pillager.bone("arms").visible);
        assertTrue(pillager.bone("right_arm").visible && pillager.bone("left_arm").visible);
        assertTrue(pillager.bone("right_arm").xRot < -0.5F);

        // Evoker arcane spellcasting flares emissive cuffs & raises both arms
        VillagePeopleModel<VillagePeopleState> evoker = loadModel("evoker/default", IllagerAnimator.STATE);
        VillagePeopleState idleEvoker = new VillagePeopleState();
        idleEvoker.mobKind = VillagePeopleState.MobKind.EVOKER;
        idleEvoker.illagerArmPose = VillagePeopleState.IllagerArmPose.CROSSED;
        evoker.setupAnim(idleEvoker);
        assertFalse(evoker.bone("emissive_cuff_r").visible, "Calm evoker cuffs should stay tucked");

        VillagePeopleState casting = new VillagePeopleState();
        casting.mobKind = VillagePeopleState.MobKind.EVOKER;
        casting.illagerArmPose = VillagePeopleState.IllagerArmPose.SPELLCASTING;
        casting.castingSpell = true;
        casting.ageInTicks = 24.0F;
        evoker.setupAnim(casting);
        assertTrue(evoker.bone("right_arm").xRot < -2.0F && evoker.bone("left_arm").xRot < -2.0F, "Casting evoker must raise both arms overhead");
        assertTrue(evoker.bone("right_arm").zRot < -0.25F && evoker.bone("left_arm").zRot > 0.25F, "Casting evoker raised arms must splay outward, not cross the face");
        assertTrue(evoker.bone("emissive_cuff_r").visible && evoker.bone("emissive_cuff_l").visible, "Casting evoker must illuminate arcane cuff runes");
    }

    @Test
    void snowGolemTogglesPumpkinHeadAndAnimatesShearedFace() throws Exception {
        VillagePeopleModel<VillagePeopleState> golem = loadModel("snow_golem/default", SnowGolemAnimator.STATE);

        // With carved pumpkin on: pumpkin visible, carrot nose hidden so it never clips through
        VillagePeopleState withPumpkin = new VillagePeopleState();
        withPumpkin.mobKind = VillagePeopleState.MobKind.SNOW_GOLEM;
        withPumpkin.hasPumpkin = true;
        withPumpkin.walkAnimationSpeed = 0.8F;
        withPumpkin.ageInTicks = 14.0F;
        golem.setupAnim(withPumpkin);
        assertTrue(golem.bone("pumpkin_head").visible, "Pumpkin head must be visible when hasPumpkin is true");
        assertFalse(golem.bone("nose").visible, "Carrot nose must be hidden under carved pumpkin");

        // Sheared snow golem: pumpkin hidden, carrot nose & eyes visible and animated
        VillagePeopleState sheared = new VillagePeopleState();
        sheared.mobKind = VillagePeopleState.MobKind.SNOW_GOLEM;
        sheared.hasPumpkin = false;
        sheared.ageInTicks = 14.0F;
        golem.setupAnim(sheared);
        assertFalse(golem.bone("pumpkin_head").visible, "Sheared snow golem must hide pumpkin_head");
        assertTrue(golem.bone("nose").visible, "Sheared snow golem must show 3D carrot nose");
        assertTrue(golem.bone("left_pupil").visible || golem.bone("left_eyelid").visible, "Sheared snow golem must show animated eyes");
    }

    @Test
    void ravagerAttackLungeRoarJawAndStunDroop() throws Exception {
        VillagePeopleModel<VillagePeopleState> ravager = loadModel("ravager/default", RavagerAnimator.STATE);
        ModelPart neck = ravager.bone("neck");
        ModelPart head = ravager.bone("head");
        ModelPart mouth = ravager.bone("mouth");
        assertNotNull(neck);
        assertNotNull(head);
        assertNotNull(mouth);
        ravager.resetAllBones();
        float restNeckZ = neck.z;

        // Quadruped diagonal leg gait
        VillagePeopleState walk = new VillagePeopleState();
        walk.mobKind = VillagePeopleState.MobKind.RAVAGER;
        walk.walkAnimationPos = 0.0F;
        walk.walkAnimationSpeed = 0.9F;
        walk.ageInTicks = 10.0F;
        ravager.setupAnim(walk);
        assertEquals(ravager.bone("right_front_leg").xRot, ravager.bone("left_hind_leg").xRot, 1e-4F);
        assertTrue(ravager.bone("right_front_leg").xRot * ravager.bone("left_front_leg").xRot < 0.0F);

        // Bite attack lunges neck forward (-Z) and opens jaw (+xRot)
        VillagePeopleState bite = new VillagePeopleState();
        bite.mobKind = VillagePeopleState.MobKind.RAVAGER;
        bite.ravagerAttackTick = 6.5F;
        bite.ageInTicks = 12.0F;
        ravager.setupAnim(bite);
        assertTrue(neck.z < restNeckZ - 2.0F, "Attacking ravager neck must extend forward, got z=" + neck.z);
        assertTrue(mouth.xRot > 0.35F, "Attacking ravager jaw must open wide, got " + mouth.xRot);

        // Roar rears head upward (-xRot) and opens mouth wide
        VillagePeopleState roar = new VillagePeopleState();
        roar.mobKind = VillagePeopleState.MobKind.RAVAGER;
        roar.ravagerRoarTick = 10.0F;
        roar.ageInTicks = 14.0F;
        ravager.setupAnim(roar);
        assertTrue(head.xRot < -0.20F, "Roaring ravager head must rear upward, got " + head.xRot);
        assertTrue(mouth.xRot > 0.50F, "Roaring ravager mouth must open wide, got " + mouth.xRot);

        // Shield stun droops neck & head downward
        VillagePeopleState stunned = new VillagePeopleState();
        stunned.mobKind = VillagePeopleState.MobKind.RAVAGER;
        stunned.ravagerStunnedTick = 24.0F;
        stunned.ageInTicks = 16.0F;
        ravager.setupAnim(stunned);
        assertTrue(neck.xRot > 0.25F, "Stunned ravager neck must droop downward, got " + neck.xRot);
        assertTrue(head.xRot > 0.15F, "Stunned ravager head must droop downward, got " + head.xRot);

        // Closed eyes hide emissive_eyes cleanly
        VillagePeopleState closed = new VillagePeopleState();
        closed.mobKind = VillagePeopleState.MobKind.RAVAGER;
        closed.sleeping = true;
        ravager.setupAnim(closed);
        assertFalse(ravager.bone("emissive_eyes").visible, "Closed eyelids must hide ravager emissive eyes");
    }

    @Test
    void spiritAnimatorDrivesVexChargingAndAllayDanceSpinHold() throws Exception {
        // Vex charging raises sword arm, pitches body forward, and flutters twin wings symmetrically
        VillagePeopleModel<VillagePeopleState> vex = loadModel("vex/default", SpiritAnimator.VEX_STATE);
        VillagePeopleState charge = new VillagePeopleState();
        charge.mobKind = VillagePeopleState.MobKind.VEX;
        charge.vexCharging = true;
        charge.walkAnimationSpeed = 0.85F;
        charge.ageInTicks = 10.0F;
        vex.setupAnim(charge);
        assertTrue(vex.bone("body").xRot > 0.55F, "Charging vex must pitch forward");
        assertTrue(vex.bone("right_arm").xRot < -1.5F, "Charging vex must raise sword arm");
        assertTrue(vex.bone("right_arm").zRot < -0.10F, "Charging vex raised sword arm must angle outward, not across the forehead");
        assertEquals(vex.bone("right_wing").yRot, -vex.bone("left_wing").yRot, 1e-4F, "Spirit wings must mirror symmetrically");

        // Allay holding item cradles both arms forward; spinning rotates body 360 degrees
        VillagePeopleModel<VillagePeopleState> allay = loadModel("allay/default", SpiritAnimator.ALLAY_STATE);
        ModelPart allayBrow = allay.bone("left_eyebrow");
        assertNotNull(allayBrow);
        allay.resetAllBones();
        float restBrowY = allayBrow.y;

        VillagePeopleState spinHold = new VillagePeopleState();
        spinHold.mobKind = VillagePeopleState.MobKind.ALLAY;
        spinHold.allayHoldingProgress = 1.0F;
        spinHold.holdingItem = true;
        spinHold.allaySpinning = true;
        spinHold.allaySpinningProgress = 0.5F;
        spinHold.panicking = true;
        spinHold.ageInTicks = 18.0F;
        allay.setupAnim(spinHold);
        assertTrue(allay.bone("right_arm").xRot < -0.85F && allay.bone("left_arm").xRot < -0.85F, "Item-carrying allay must lift both arms forward");
        assertEquals((float) Math.PI, allay.bone("body").yRot, 1e-3F, "Half-spin allay must rotate body by PI radians");
        float browDy = allayBrow.y - restBrowY;
        assertTrue(browDy >= FaceAnimationHelper.BrowLimits.BABY.minY() - 1e-4F && browDy <= FaceAnimationHelper.BrowLimits.BABY.maxY() + 1e-4F,
                "Allay brow must stay strictly within BABY limits, got " + browDy);

        // Allay dancing sways body and waves arms
        VillagePeopleState dance = new VillagePeopleState();
        dance.mobKind = VillagePeopleState.MobKind.ALLAY;
        dance.allayDancing = true;
        dance.ageInTicks = 5.0F;
        allay.setupAnim(dance);
        assertTrue(Math.abs(allay.bone("body").zRot) > 0.05F, "Dancing allay must sway rhythmically");
    }

    @Test
    void illusionerBowAimingAndSpellcastingCuffs() throws Exception {
        VillagePeopleModel<VillagePeopleState> illusioner = loadModel("illusioner/default", IllagerAnimator.STATE);

        VillagePeopleState calm = new VillagePeopleState();
        calm.mobKind = VillagePeopleState.MobKind.ILLUSIONER;
        calm.illagerArmPose = VillagePeopleState.IllagerArmPose.CROSSED;
        illusioner.setupAnim(calm);
        assertTrue(illusioner.bone("arms").visible);
        assertFalse(illusioner.bone("emissive_cuff_r").visible);

        VillagePeopleState bow = new VillagePeopleState();
        bow.mobKind = VillagePeopleState.MobKind.ILLUSIONER;
        bow.illagerArmPose = VillagePeopleState.IllagerArmPose.BOW_AND_ARROW;
        bow.mainArmRight = false;
        illusioner.setupAnim(bow);
        assertFalse(illusioner.bone("arms").visible);
        assertTrue(illusioner.bone("left_arm").xRot < -1.2F, "Left-handed illusioner must raise left bow arm");
        assertTrue(illusioner.bone("right_arm").yRot < -0.2F, "Left-handed illusioner must pull string with right arm");

        VillagePeopleState cast = new VillagePeopleState();
        cast.mobKind = VillagePeopleState.MobKind.ILLUSIONER;
        cast.illagerArmPose = VillagePeopleState.IllagerArmPose.SPELLCASTING;
        cast.castingSpell = true;
        cast.ageInTicks = 22.0F;
        illusioner.setupAnim(cast);
        assertTrue(illusioner.bone("emissive_cuff_r").visible && illusioner.bone("emissive_cuff_l").visible);
        assertNotNull(illusioner.bone("emissive_runes"));
    }

    @Test
    void soundAndEntityEventReactionsDriveDistinctVillagerExpressions() throws Exception {
        // Sound path and vanilla entity event classification
        assertEquals(VillagePeopleState.ReactionKind.HAPPY, ClientReactionTracker.classifySoundPath("entity.villager.yes"));
        assertEquals(VillagePeopleState.ReactionKind.HAPPY, ClientReactionTracker.classifySoundPath("entity.villager.celebrate"));
        assertEquals(VillagePeopleState.ReactionKind.ANNOYED, ClientReactionTracker.classifySoundPath("entity.villager.no"));
        assertEquals(VillagePeopleState.ReactionKind.CURIOUS, ClientReactionTracker.classifySoundPath("entity.villager.trade"));
        assertEquals(VillagePeopleState.ReactionKind.TALKING, ClientReactionTracker.classifySoundPath("entity.villager.ambient"));
        assertEquals(VillagePeopleState.ReactionKind.WORKING, ClientReactionTracker.classifySoundPath("entity.villager.work_librarian"));
        assertEquals(VillagePeopleState.ReactionKind.STARTLED, ClientReactionTracker.classifySoundPath("entity.villager.hurt"));
        assertEquals(VillagePeopleState.ReactionKind.CURIOUS, ClientReactionTracker.classifySoundPath("entity.wandering_trader.trade"));

        assertEquals(VillagePeopleState.ReactionKind.HAPPY, ClientReactionTracker.classifyEntityEvent((byte) 12));
        assertEquals(VillagePeopleState.ReactionKind.ANNOYED, ClientReactionTracker.classifyEntityEvent((byte) 13));
        assertEquals(VillagePeopleState.ReactionKind.HAPPY, ClientReactionTracker.classifyEntityEvent((byte) 14));
        assertEquals(VillagePeopleState.ReactionKind.STARTLED, ClientReactionTracker.classifyEntityEvent((byte) 42));

        // Priority & timed decay sampling
        ClientReactionTracker.clear();
        try {
            ClientReactionTracker.record(77, VillagePeopleState.ReactionKind.TALKING, 100L);
            ClientReactionTracker.record(77, VillagePeopleState.ReactionKind.HAPPY, 102L);
            // Lower priority talking must not overwrite active HAPPY
            ClientReactionTracker.record(77, VillagePeopleState.ReactionKind.TALKING, 104L);

            VillagePeopleState sampled = new VillagePeopleState();
            ClientReactionTracker.sample(77, 112L, 0.0F, sampled);
            assertEquals(VillagePeopleState.ReactionKind.HAPPY, sampled.reaction);
            assertTrue(sampled.reactionIntensity > 0.9F, "Mid-reaction intensity should be near 1.0");

            // After expiration, reaction clears to NONE
            ClientReactionTracker.sample(77, 200L, 0.0F, sampled);
            assertEquals(VillagePeopleState.ReactionKind.NONE, sampled.reaction);
            assertEquals(0.0F, sampled.reactionIntensity, 1e-4F);
        } finally {
            ClientReactionTracker.clear();
        }

        // Verify distinct facial outputs: CURIOUS cocks one brow higher than the other; HAPPY squints softly; STARTLED lifts brows high
        VillagePeopleModel<VillagePeopleState> villager = loadModel("villager/adult", HumanoidBodyAnimator.VILLAGER_STATE);
        ModelPart leftBrow = villager.bone("left_eyebrow");
        ModelPart rightBrow = villager.bone("right_eyebrow");
        ModelPart leftLid = villager.bone("left_eyelid");
        assertNotNull(leftBrow);
        assertNotNull(rightBrow);
        assertNotNull(leftLid);

        VillagePeopleState curious = new VillagePeopleState();
        curious.mobKind = VillagePeopleState.MobKind.VILLAGER;
        curious.entitySeed = 42;
        curious.ageInTicks = 10.0F;
        curious.reaction = VillagePeopleState.ReactionKind.CURIOUS;
        curious.reactionProgress = 0.4F;
        curious.reactionIntensity = 1.0F;
        villager.setupAnim(curious);
        assertTrue(Math.abs(leftBrow.y - rightBrow.y) > 0.35F, "Curious trade reaction must cock one eyebrow higher than the other");

        VillagePeopleState happy = new VillagePeopleState();
        happy.mobKind = VillagePeopleState.MobKind.VILLAGER;
        happy.entitySeed = 42;
        happy.ageInTicks = 10.0F;
        happy.reaction = VillagePeopleState.ReactionKind.HAPPY;
        happy.reactionProgress = 0.4F;
        happy.reactionIntensity = 1.0F;
        villager.setupAnim(happy);
        assertTrue(leftLid.visible && leftLid.yScale >= 0.30F && leftLid.yScale <= 0.50F,
                "Happy reaction should produce a warm gentle eye squint, got yScale=" + leftLid.yScale);

        // Baby villager startled reaction must remain strictly inside BABY brow clamp limits
        VillagePeopleModel<VillagePeopleState> baby = loadModel("villager/baby", HumanoidBodyAnimator.VILLAGER_STATE);
        ModelPart babyBrow = baby.bone("left_eyebrow");
        assertNotNull(babyBrow);
        baby.resetAllBones();
        float babyRestY = babyBrow.y;
        VillagePeopleState startledBaby = new VillagePeopleState();
        startledBaby.mobKind = VillagePeopleState.MobKind.VILLAGER;
        startledBaby.baby = true;
        startledBaby.reaction = VillagePeopleState.ReactionKind.STARTLED;
        startledBaby.reactionProgress = 0.4F;
        startledBaby.reactionIntensity = 1.0F;
        baby.setupAnim(startledBaby);
        float babyDy = babyBrow.y - babyRestY;
        assertTrue(babyDy >= FaceAnimationHelper.BrowLimits.BABY.minY() - 1e-4F
                && babyDy <= FaceAnimationHelper.BrowLimits.BABY.maxY() + 1e-4F,
                "Startled baby brow must stay clamped within BABY limits, got " + babyDy);
    }

    @Test
    void copperGolemOxidationPacingAntennaSpinAndChestPoses() throws Exception {
        VillagePeopleModel<VillagePeopleState> copper = loadModel("copper_golem/default", CopperGolemAnimator.STATE);

        // Unaffected vs oxidized walk pacing & spinning lightning rod + back windup gear
        VillagePeopleState fresh = new VillagePeopleState();
        fresh.mobKind = VillagePeopleState.MobKind.COPPER_GOLEM;
        fresh.copperOxidation = VillagePeopleState.CopperOxidation.UNAFFECTED;
        fresh.copperIdleSpinning = true;
        fresh.walkAnimationPos = 3.0F;
        fresh.walkAnimationSpeed = 0.8F;
        fresh.ageInTicks = 25.0F;
        copper.setupAnim(fresh);
        float freshAntennaSpin = Math.abs(copper.bone("antenna").yRot);
        float freshGearSpin = Math.abs(copper.bone("gear_back").zRot);
        assertTrue(freshAntennaSpin > 1.0F, "Spinning unaffected Copper Golem antenna must rotate dynamically");
        assertTrue(freshGearSpin > 0.5F, "Copper Golem back windup gear must rotate during walk");

        VillagePeopleState oxidized = new VillagePeopleState();
        oxidized.mobKind = VillagePeopleState.MobKind.COPPER_GOLEM;
        oxidized.copperOxidation = VillagePeopleState.CopperOxidation.OXIDIZED;
        oxidized.copperIdleSpinning = true;
        oxidized.walkAnimationPos = 3.0F;
        oxidized.walkAnimationSpeed = 0.8F;
        oxidized.ageInTicks = 25.0F;
        copper.setupAnim(oxidized);
        assertTrue(Math.abs(copper.bone("gear_back").zRot) < freshGearSpin, "Oxidized Copper Golem must turn slower than unaffected");

        // Chest interaction raises both arms forward
        VillagePeopleState sorting = new VillagePeopleState();
        sorting.mobKind = VillagePeopleState.MobKind.COPPER_GOLEM;
        sorting.copperAction = VillagePeopleState.CopperAction.GETTING_ITEM;
        sorting.ageInTicks = 12.0F;
        copper.setupAnim(sorting);
        assertTrue(copper.bone("right_arm").xRot < -1.0F && copper.bone("left_arm").xRot < -1.0F,
                "Chest-sorting Copper Golem must reach both arms forward");
    }

    @Test
    void villageCatSittingCurledSleepEarPinAndBellSwing() throws Exception {
        VillagePeopleModel<VillagePeopleState> cat = loadModel("cat/adult", CatAnimator.STATE);

        // Sitting raises chest and tucks hind legs
        VillagePeopleState sit = new VillagePeopleState();
        sit.mobKind = VillagePeopleState.MobKind.CAT;
        sit.catSitting = true;
        sit.ageInTicks = 18.0F;
        cat.setupAnim(sit);
        assertTrue(cat.bone("body").xRot < -0.4F, "Sitting cat torso must angle upright");
        assertTrue(cat.bone("right_hind_leg").xRot < -1.0F, "Sitting cat hind legs must tuck cleanly");

        // Curled sleeping closes eyelids and curls articulated 2-segment tail
        VillagePeopleState curled = new VillagePeopleState();
        curled.mobKind = VillagePeopleState.MobKind.CAT;
        curled.catLieDownAmount = 1.0F;
        curled.catLieDownTailAmount = 1.0F;
        curled.ageInTicks = 18.0F;
        cat.setupAnim(curled);
        assertTrue(cat.bone("left_eyelid").visible && cat.bone("left_eyelid").yScale >= 0.95F,
                "Curled sleeping cat must close eyelids");
        assertTrue(cat.bone("tail_tip").yRot > 0.7F, "Curled sleeping cat tail tip must wrap snugly");

        // Hissing reaction pins ears backward
        assertEquals(VillagePeopleState.ReactionKind.ANNOYED, ClientReactionTracker.classifySoundPath("entity.cat.hiss"));
        assertEquals(VillagePeopleState.ReactionKind.HAPPY, ClientReactionTracker.classifySoundPath("entity.cat.purr"));
        VillagePeopleState hiss = new VillagePeopleState();
        hiss.mobKind = VillagePeopleState.MobKind.CAT;
        hiss.reaction = VillagePeopleState.ReactionKind.ANNOYED;
        hiss.reactionIntensity = 1.0F;
        hiss.ageInTicks = 12.0F;
        cat.setupAnim(hiss);
        assertTrue(cat.bone("ear_right").zRot > 0.30F && cat.bone("ear_left").zRot < -0.30F,
                "Hissing cat must pin ears outward/back");

        // Collar bell swings when walking
        VillagePeopleModel<VillagePeopleState> bell = loadModel("cat/bell_adult", CatAnimator.STATE);
        VillagePeopleState walk = new VillagePeopleState();
        walk.mobKind = VillagePeopleState.MobKind.CAT;
        walk.walkAnimationPos = 2.0F;
        walk.walkAnimationSpeed = 0.85F;
        walk.ageInTicks = 10.0F;
        bell.setupAnim(walk);
        assertNotEquals(0.0F, bell.bone("bell").zRot, "Walking cat bell must swing dynamically");
    }

    @Test
    void llamaSpitRecoilPillagerCrossbowKickAndVillagerQuirks() throws Exception {
        // Llama spit reaction pins ears and snaps head/neck
        assertEquals(VillagePeopleState.ReactionKind.ANNOYED, ClientReactionTracker.classifySoundPath("entity.llama.spit"));
        VillagePeopleModel<VillagePeopleState> llama = loadModel("trader_llama/adult", TraderLlamaAnimator.STATE);
        VillagePeopleState spit = new VillagePeopleState();
        spit.mobKind = VillagePeopleState.MobKind.LLAMA;
        spit.reaction = VillagePeopleState.ReactionKind.ANNOYED;
        spit.reactionProgress = 0.25F;
        spit.reactionIntensity = 1.0F;
        spit.ageInTicks = 14.0F;
        llama.setupAnim(spit);
        assertTrue(llama.bone("ear_left").xRot < -0.5F && llama.bone("ear_right").xRot < -0.5F,
                "Spitting llama must pin ears flat back");
        assertTrue(Math.abs(llama.bone("head").xRot) > 0.20F, "Spitting llama head must snap with spit recoil");

        // Pillager crossbow shot sound drives recoil kickback
        assertEquals(VillagePeopleState.ReactionKind.WORKING, ClientReactionTracker.classifySoundPath("item.crossbow.shoot"));
        VillagePeopleModel<VillagePeopleState> pillager = loadModel("pillager/default", IllagerAnimator.STATE);
        VillagePeopleState aimRest = new VillagePeopleState();
        aimRest.mobKind = VillagePeopleState.MobKind.PILLAGER;
        aimRest.illagerArmPose = VillagePeopleState.IllagerArmPose.CROSSBOW_HOLD;
        aimRest.ageInTicks = 12.0F;
        pillager.setupAnim(aimRest);
        float restArmX = pillager.bone("right_arm").xRot;

        VillagePeopleState recoil = new VillagePeopleState();
        recoil.mobKind = VillagePeopleState.MobKind.PILLAGER;
        recoil.illagerArmPose = VillagePeopleState.IllagerArmPose.CROSSBOW_HOLD;
        recoil.reaction = VillagePeopleState.ReactionKind.WORKING;
        recoil.reactionProgress = 0.22F;
        recoil.reactionIntensity = 1.0F;
        recoil.ageInTicks = 12.0F;
        pillager.setupAnim(recoil);
        assertTrue(pillager.bone("right_arm").xRot < restArmX - 0.15F,
                "Crossbow shot recoil must kick aiming arm upward/back");

        // Librarian idle reading quirk tilts head downward periodically
        VillagePeopleModel<VillagePeopleState> villager = loadModel("villager/adult", HumanoidBodyAnimator.VILLAGER_STATE);
        boolean sawReadingDip = false;
        for (int t = 0; t < 240; t++) {
            VillagePeopleState lib = new VillagePeopleState();
            lib.mobKind = VillagePeopleState.MobKind.VILLAGER;
            lib.profession = "librarian";
            lib.entitySeed = 17;
            lib.ageInTicks = t;
            villager.setupAnim(lib);
            if (villager.bone("head").xRot > 0.12F) {
                sawReadingDip = true;
                break;
            }
        }
        assertTrue(sawReadingDip, "Calm Librarian should periodically perform subtle downward reading glance");

        // Baby villager playful idle hop raises root upward periodically
        VillagePeopleModel<VillagePeopleState> baby = loadModel("villager/baby", HumanoidBodyAnimator.VILLAGER_STATE);
        baby.resetAllBones();
        float restRootY = baby.bone("root").y;
        boolean sawBabyHop = false;
        for (int t = 0; t < 240; t++) {
            VillagePeopleState b = new VillagePeopleState();
            b.mobKind = VillagePeopleState.MobKind.VILLAGER;
            b.baby = true;
            b.entitySeed = 29;
            b.ageInTicks = t;
            baby.setupAnim(b);
            if (baby.bone("root").y < restRootY - 0.5F) {
                sawBabyHop = true;
                break;
            }
        }
        assertTrue(sawBabyHop, "Calm Baby Villager should periodically perform playful idle hops");
    }

    @Test
    void zeroNaNsAcrossRandomizedStateSweep() throws Exception {
        VillagePeopleModel<VillagePeopleState> v = loadModel("villager/adult", HumanoidBodyAnimator.VILLAGER_STATE);
        VillagePeopleModel<VillagePeopleState> l = loadModel("trader_llama/adult", TraderLlamaAnimator.STATE);
        VillagePeopleModel<VillagePeopleState> g = loadModel("iron_golem/default", IronGolemAnimator.STATE);
        VillagePeopleModel<VillagePeopleState> r = loadModel("ravager/default", RavagerAnimator.STATE);
        VillagePeopleModel<VillagePeopleState> vx = loadModel("vex/default", SpiritAnimator.VEX_STATE);
        VillagePeopleModel<VillagePeopleState> al = loadModel("allay/default", SpiritAnimator.ALLAY_STATE);
        VillagePeopleModel<VillagePeopleState> il = loadModel("illusioner/default", IllagerAnimator.STATE);
        VillagePeopleModel<VillagePeopleState> cg = loadModel("copper_golem/default", CopperGolemAnimator.STATE);
        VillagePeopleModel<VillagePeopleState> ct = loadModel("cat/adult", CatAnimator.STATE);

        for (int i = 0; i < 60; i++) {
            VillagePeopleState s = new VillagePeopleState();
            s.entitySeed = i * 9781;
            s.ageInTicks = i * 3.7F;
            s.walkAnimationPos = i * 0.8F;
            s.walkAnimationSpeed = (i % 10) * 0.12F;
            s.headYaw = (i % 9 - 4) * 18.0F;
            s.headPitch = (i % 7 - 3) * 12.0F;
            s.sleeping = (i % 11 == 0);
            s.passenger = (i % 7 == 0);
            s.inWater = (i % 5 == 0);
            s.panicking = (i % 6 == 0);
            s.unhappy = (i % 8 == 0);
            s.hurtProgress = (i % 9 == 0) ? 0.7F : 0.0F;
            s.attackTicksRemaining = (i % 4 == 0) ? 4.5F : 0.0F;
            s.offerFlowerTick = (i % 13 == 0) ? 60 : 0;
            s.ravagerAttackTick = (i % 5 == 0) ? 5.5F : 0.0F;
            s.ravagerStunnedTick = (i % 7 == 0) ? 18.0F : 0.0F;
            s.ravagerRoarTick = (i % 9 == 0) ? 12.0F : 0.0F;
            s.vexCharging = (i % 3 == 0);
            s.allayDancing = (i % 4 == 0);
            s.allaySpinning = (i % 6 == 0);
            s.allaySpinningProgress = (i % 10) * 0.1F;
            s.allayHoldingProgress = (i % 5) * 0.25F;
            s.copperOxidation = VillagePeopleState.CopperOxidation.values()[i % 4];
            s.copperAction = VillagePeopleState.CopperAction.values()[i % 5];
            s.copperIdleSpinning = (i % 3 == 0);
            s.catSitting = (i % 4 == 0);
            s.catCrouching = (i % 5 == 0);
            s.catSprinting = (i % 6 == 0);
            s.catLieDownAmount = (i % 7 == 0) ? 0.85F : 0.0F;
            s.catLieDownTailAmount = s.catLieDownAmount;

            v.setupAnim(s);
            l.setupAnim(s);
            g.setupAnim(s);
            r.setupAnim(s);
            vx.setupAnim(s);
            al.setupAnim(s);
            il.setupAnim(s);
            cg.setupAnim(s);
            ct.setupAnim(s);
            assertFinite(v.bone("head"));
            assertFinite(v.bone("right_leg"));
            assertFinite(l.bone("neck"));
            assertFinite(g.bone("right_arm"));
            assertFinite(r.bone("mouth"));
            assertFinite(vx.bone("right_wing"));
            assertFinite(al.bone("body"));
            assertFinite(il.bone("head"));
            assertFinite(cg.bone("antenna"));
            assertFinite(ct.bone("tail_tip"));
        }
    }

    private static void assertFinite(ModelPart part) {
        assertNotNull(part);
        assertTrue(Float.isFinite(part.x) && Float.isFinite(part.y) && Float.isFinite(part.z));
        assertTrue(Float.isFinite(part.xRot) && Float.isFinite(part.yRot) && Float.isFinite(part.zRot));
        assertTrue(Float.isFinite(part.xScale) && Float.isFinite(part.yScale) && Float.isFinite(part.zScale));
    }

    private VillagePeopleModel<VillagePeopleState> loadModel(
            String key,
            VillagePeopleModel.Animator<VillagePeopleState> animator
    ) throws Exception {
        String resourcePath = "/assets/villagepeople/models/mob/" + key + ".json";
        try (InputStream in = getClass().getResourceAsStream(resourcePath)) {
            assertNotNull(in, "Missing model: " + resourcePath);
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            BakedMobModel baked = BakedMobModel.bake(key, MobModelDefinition.fromJson(json, key));
            return VillagePeopleModel.solid(baked, animator);
        }
    }
}
