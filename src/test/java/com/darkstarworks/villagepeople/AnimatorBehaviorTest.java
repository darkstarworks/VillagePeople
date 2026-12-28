package com.darkstarworks.villagepeople;

import com.darkstarworks.villagepeople.animation.FaceAnimationHelper;
import com.darkstarworks.villagepeople.animation.HumanoidBodyAnimator;
import com.darkstarworks.villagepeople.animation.IllagerAnimator;
import com.darkstarworks.villagepeople.animation.IronGolemAnimator;
import com.darkstarworks.villagepeople.animation.SnowGolemAnimator;
import com.darkstarworks.villagepeople.animation.TraderLlamaAnimator;
import com.darkstarworks.villagepeople.model.BakedMobModel;
import com.darkstarworks.villagepeople.model.MobModelDefinition;
import com.darkstarworks.villagepeople.model.VillagePeopleModel;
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
    void zeroNaNsAcrossRandomizedStateSweep() throws Exception {
        VillagePeopleModel<VillagePeopleState> v = loadModel("villager/adult", HumanoidBodyAnimator.VILLAGER_STATE);
        VillagePeopleModel<VillagePeopleState> l = loadModel("trader_llama/adult", TraderLlamaAnimator.STATE);
        VillagePeopleModel<VillagePeopleState> g = loadModel("iron_golem/default", IronGolemAnimator.STATE);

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

            v.setupAnim(s);
            l.setupAnim(s);
            g.setupAnim(s);
            assertFinite(v.bone("head"));
            assertFinite(v.bone("right_leg"));
            assertFinite(l.bone("neck"));
            assertFinite(g.bone("right_arm"));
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
