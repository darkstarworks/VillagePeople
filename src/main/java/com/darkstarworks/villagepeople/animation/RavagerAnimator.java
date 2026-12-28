package com.darkstarworks.villagepeople.animation;

import com.darkstarworks.villagepeople.model.VillagePeopleModel;
import com.darkstarworks.villagepeople.state.VillagePeopleState;
import net.minecraft.client.model.geom.ModelPart;
//? if >=1.21.11 {
import com.darkstarworks.villagepeople.state.VillagePeopleStateHolder;
import net.minecraft.client.renderer.entity.state.RavagerRenderState;
//?}

/**
 * Clean-room procedural animator for Ravagers:
 * heavy quadruped stomp cadence, neck-lunging chomp attack, wide-jaw roar recoil,
 * shield-stunned head droop and dizzy sway, tail whip, and glowing expressive eyes.
 */
public final class RavagerAnimator {
    public static final VillagePeopleModel.Animator<VillagePeopleState> STATE = RavagerAnimator::animate;

    //? if >=1.21.11 {
    public static final VillagePeopleModel.Animator<RavagerRenderState> INSTANCE =
            (model, state) -> animate(model, VillagePeopleStateHolder.of(state));
    //?}

    private RavagerAnimator() {}

    public static void animate(VillagePeopleModel<?> model, VillagePeopleState vp) {
        float age = vp.ageInTicks;
        float walkPos = vp.walkAnimationPos;
        float walkSpeed = AnimationMath.clamp(vp.walkAnimationSpeed, 0.0F, 1.25F);
        float breath = AnimationMath.breathWave(age * 0.78F, vp.entitySeed, false);
        float phase = AnimationMath.seedPhase(vp.entitySeed);

        boolean seated = vp.passenger;
        boolean swimming = vp.inWater && !seated;
        boolean attacking = vp.ravagerAttackTick > 0.0F;
        boolean stunned = vp.ravagerStunnedTick > 0.0F;
        boolean roaring = vp.ravagerRoarTick > 0.0F;

        // 1. Heavy torso stomp bounce, breathing heave, and lateral weight shift
        float bodyBounce;
        float bodyPitch;
        float bodyRoll = 0.0F;
        if (seated) {
            bodyBounce = 1.6F;
            bodyPitch = 0.04F + breath * 0.015F;
        } else if (swimming) {
            bodyBounce = AnimationMath.sin(age * 0.20F + phase) * 0.65F;
            bodyPitch = 0.06F;
        } else {
            bodyBounce = -Math.abs(AnimationMath.cos(walkPos * 0.55F)) * walkSpeed * 0.95F + breath * 0.22F;
            bodyPitch = walkSpeed * 0.09F + breath * 0.02F;
            bodyRoll = AnimationMath.sin(walkPos * 0.55F) * walkSpeed * 0.055F;
        }

        // Compute attack lunge, roar intensity, and stun sway envelopes
        float attackLunge = 0.0F;
        float attackSnap = 0.0F;
        if (attacking) {
            float progress = 1.0F - AnimationMath.clamp01(vp.ravagerAttackTick / 10.0F);
            attackLunge = AnimationMath.sin(progress * (float) Math.PI);
            // Jaw opens wide early in the lunge, then snaps shut on impact
            attackSnap = progress < 0.65F
                    ? AnimationMath.sin((progress / 0.65F) * (float) Math.PI)
                    : 0.0F;
            bodyPitch += 0.12F * attackLunge;
        }

        float roarIntensity = 0.0F;
        if (roaring) {
            float progress = 1.0F - AnimationMath.clamp01(vp.ravagerRoarTick / 20.0F);
            roarIntensity = AnimationMath.sin(progress * (float) Math.PI);
            bodyPitch -= 0.16F * roarIntensity;
        }

        model.addPos("body", 0.0F, bodyBounce, 0.0F);
        model.addRot("body", bodyPitch, 0.0F, bodyRoll);

        // 2. Neck & head kinematics (lunge forward on bite, rear back on roar, droop & sway when stunned)
        float headYaw = vp.headYaw * AnimationMath.DEG_TO_RAD;
        float headPitch = vp.headPitch * AnimationMath.DEG_TO_RAD;

        float neckPitch = headPitch * 0.30F + breath * 0.025F;
        float neckYaw = headYaw * 0.35F;
        float neckZ = 0.0F;
        float headLocalPitch = headPitch * 0.70F;
        float headLocalYaw = headYaw * 0.65F;
        float headLocalRoll = 0.0F;
        float mouthOpen = 0.04F + Math.max(0.0F, breath) * 0.04F;

        if (stunned) {
            float dizzy = AnimationMath.sin(age * 0.55F + phase);
            neckPitch += 0.34F;
            neckYaw += dizzy * 0.24F;
            headLocalPitch += 0.24F;
            headLocalYaw += dizzy * 0.20F;
            headLocalRoll += AnimationMath.cos(age * 0.55F + phase) * 0.16F;
            mouthOpen += 0.14F + Math.abs(dizzy) * 0.08F;
        } else {
            if (attacking) {
                neckZ -= 4.8F * attackLunge;
                neckPitch += 0.14F * attackLunge;
                headLocalPitch += 0.18F * attackLunge;
                mouthOpen += 0.64F * attackSnap;
            }
            if (roaring) {
                float roarTremor = AnimationMath.sin(age * 1.4F) * 0.045F * roarIntensity;
                neckPitch -= 0.18F * roarIntensity;
                headLocalPitch -= 0.32F * roarIntensity;
                headLocalRoll += roarTremor;
                mouthOpen += 0.74F * roarIntensity;
            }
        }

        if (vp.hurtProgress > 0.01F) {
            headLocalPitch -= vp.hurtProgress * 0.16F;
            mouthOpen += vp.hurtProgress * 0.22F;
        }

        model.addPos("neck", 0.0F, 0.0F, neckZ);
        model.addRot("neck", neckPitch, neckYaw, 0.0F);
        model.addRot("head", headLocalPitch, headLocalYaw, headLocalRoll);

        ModelPart mouth = model.bone("mouth");
        if (mouth != null) {
            mouth.xRot += AnimationMath.clamp(mouthOpen, 0.0F, 0.88F);
        }

        // 3. Stern expressive face (blinking + hurt/stun wince + emissive eyes)
        FaceAnimationHelper.animateFace(model, vp, age, FaceAnimationHelper.BrowLimits.GOLEM, false, true);

        // 4. Quadruped armored legs
        float rf, lf, rh, lh;
        if (seated) {
            rf = -0.85F;
            lf = -0.85F;
            rh = 0.75F;
            lh = 0.75F;
        } else if (swimming) {
            float kick = AnimationMath.sin(age * 0.44F + phase) * 0.45F;
            rf = 0.20F + kick;
            lf = 0.20F - kick;
            rh = 0.20F - kick;
            lh = 0.20F + kick;
        } else {
            float stride = AnimationMath.cos(walkPos * 0.55F) * 0.74F * walkSpeed;
            rf = stride;
            lh = stride;
            lf = -stride;
            rh = -stride;
        }
        model.addRot("right_front_leg", rf, 0.0F, 0.0F);
        model.addRot("left_front_leg", lf, 0.0F, 0.0F);
        model.addRot("right_hind_leg", rh, 0.0F, 0.0F);
        model.addRot("left_hind_leg", lh, 0.0F, 0.0F);

        // 5. Tail twitch
        ModelPart tail = model.bone("tail");
        if (tail != null) {
            float tailSpeed = (attacking || roaring) ? 0.55F : 0.22F;
            tail.yRot += AnimationMath.sin(age * tailSpeed + phase) * (0.16F + walkSpeed * 0.24F);
            tail.xRot += walkSpeed * 0.16F + (roaring ? 0.22F * roarIntensity : 0.0F);
        }
    }
}
