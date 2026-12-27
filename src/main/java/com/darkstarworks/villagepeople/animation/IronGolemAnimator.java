package com.darkstarworks.villagepeople.animation;

import com.darkstarworks.villagepeople.model.VillagePeopleModel;
import com.darkstarworks.villagepeople.state.VillagePeopleState;
import net.minecraft.client.model.geom.ModelPart;
//? if >=1.21.11 {
import com.darkstarworks.villagepeople.state.VillagePeopleStateHolder;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
//?}

/**
 * Clean-room procedural animator for Iron Golems:
 * heavy mechanical stride & stomp lean, stone breathing, overhead slam attack,
 * gentle flower-offering pose, expressive face + optional emissive eyes.
 */
public final class IronGolemAnimator {
    public static final VillagePeopleModel.Animator<VillagePeopleState> STATE = IronGolemAnimator::animate;

    //? if >=1.21.11 {
    public static final VillagePeopleModel.Animator<IronGolemRenderState> INSTANCE =
            (model, state) -> animate(model, VillagePeopleStateHolder.of(state));
    //?}

    private IronGolemAnimator() {}

    public static void animate(VillagePeopleModel<?> model, VillagePeopleState vp) {
        float age = vp.ageInTicks;
        float walkPos = vp.walkAnimationPos;
        float walkSpeed = AnimationMath.clamp(vp.walkAnimationSpeed, 0.0F, 1.15F);
        float breath = AnimationMath.breathWave(age * 0.72F, vp.entitySeed, false);

        boolean seated = vp.passenger;
        boolean swimming = vp.inWater && !seated;
        boolean attacking = vp.attackTicksRemaining > 0.0F;
        boolean offeringFlower = vp.offerFlowerTick > 0;

        float stompBounce = (!seated && !swimming)
                ? -Math.abs(AnimationMath.cos(walkPos * 0.45F)) * walkSpeed * 0.75F
                : (swimming ? AnimationMath.sin(age * 0.18F) * 0.45F : 1.5F);
        float torsoLean = walkSpeed * 0.12F + breath * 0.015F;
        float torsoTwist = AnimationMath.sin(walkPos * 0.45F) * walkSpeed * 0.085F;
        float torsoRoll = AnimationMath.sin(walkPos * 0.45F) * walkSpeed * 0.045F;

        if (attacking) {
            float atkPhase = 1.0F - AnimationMath.clamp01(vp.attackTicksRemaining / 10.0F);
            torsoLean += AnimationMath.sin(atkPhase * (float) Math.PI) * 0.22F;
        }

        if (model.hasBone("upper_body")) {
            model.addPos("upper_body", 0.0F, stompBounce + breath * 0.18F, 0.0F);
            model.addRot("upper_body", torsoLean, torsoTwist, torsoRoll);
        } else {
            model.addPos("body", 0.0F, stompBounce + breath * 0.18F, 0.0F);
            model.addRot("body", torsoLean, torsoTwist, torsoRoll);
        }

        float headYaw = vp.headYaw * AnimationMath.DEG_TO_RAD - torsoTwist * 0.65F;
        float headPitch = vp.headPitch * AnimationMath.DEG_TO_RAD - torsoLean * 0.65F + breath * 0.018F;
        if (offeringFlower) {
            headPitch += 0.16F;
        }
        model.addRot("head", headPitch, headYaw, 0.0F);

        boolean stern = attacking || vp.aggressive || vp.hurtProgress > 0.1F;
        FaceAnimationHelper.animateFace(model, vp, age, FaceAnimationHelper.BrowLimits.GOLEM, offeringFlower, stern);

        ModelPart rightArm = model.bone("right_arm");
        ModelPart leftArm = model.bone("left_arm");
        float rArmX;
        float lArmX;
        float rArmZ = 0.04F;
        float lArmZ = -0.04F;

        if (attacking) {
            float t = vp.attackTicksRemaining;
            float slam = -2.05F + 1.55F * triangleWave(t, 10.0F);
            rArmX = slam;
            lArmX = slam;
        } else if (offeringFlower) {
            float gentleLift = -0.82F + 0.025F * AnimationMath.sin(age * 0.12F);
            rArmX = gentleLift;
            lArmX = -0.06F + breath * 0.02F;
            rArmZ = -0.05F;
        } else if (swimming) {
            float paddle = AnimationMath.sin(age * 0.36F) * 0.42F;
            rArmX = -0.55F + paddle;
            lArmX = -0.55F - paddle;
            rArmZ = 0.18F;
            lArmZ = -0.18F;
        } else {
            float armSwing = AnimationMath.cos(walkPos * 0.45F) * 0.92F * walkSpeed;
            rArmX = -armSwing + breath * 0.025F;
            lArmX = armSwing - breath * 0.025F;
        }

        if (rightArm != null) {
            rightArm.xRot += rArmX;
            rightArm.zRot += rArmZ;
        }
        if (leftArm != null) {
            leftArm.xRot += lArmX;
            leftArm.zRot += lArmZ;
        }

        float rLegX;
        float lLegX;
        if (seated) {
            rLegX = -1.25F;
            lLegX = -1.25F;
        } else if (swimming) {
            float kick = AnimationMath.sin(age * 0.38F) * 0.38F;
            rLegX = 0.18F + kick;
            lLegX = 0.18F - kick;
        } else {
            float legSwing = AnimationMath.cos(walkPos * 0.45F) * 0.72F * walkSpeed;
            rLegX = legSwing;
            lLegX = -legSwing;
        }
        model.addRot("right_leg", rLegX, 0.0F, 0.0F);
        model.addRot("left_leg", lLegX, 0.0F, 0.0F);
    }

    private static float triangleWave(float ticks, float period) {
        return (Math.abs(ticks % period - period * 0.5F) - period * 0.25F) / (period * 0.25F);
    }
}
