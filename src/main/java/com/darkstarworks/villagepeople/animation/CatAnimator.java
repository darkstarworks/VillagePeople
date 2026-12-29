package com.darkstarworks.villagepeople.animation;

import com.darkstarworks.villagepeople.model.VillagePeopleModel;
import com.darkstarworks.villagepeople.state.VillagePeopleState;
import net.minecraft.client.model.geom.ModelPart;
//? if >=1.21.11 {
import com.darkstarworks.villagepeople.state.VillagePeopleStateHolder;
import net.minecraft.client.renderer.entity.state.CatRenderState;
//?}

/**
 * Clean-room procedural feline animator for adult and baby Village Cats, plus
 * their modular 3D dyeable collars and swinging golden village bells.
 * Supports walking, stalking crouch, sprinting, proud sitting, curled sleeping
 * (harmonized with vanilla's 90-degree lie-down roll), stretching, articulated
 * 2-segment tail swish, expressive ear twitches/pins, and blinking feline eyes.
 */
public final class CatAnimator {
    public static final VillagePeopleModel.Animator<VillagePeopleState> STATE = CatAnimator::animate;

    //? if >=1.21.11 {
    public static final VillagePeopleModel.Animator<CatRenderState> INSTANCE =
            (model, state) -> animate(model, VillagePeopleStateHolder.of(state));
    //?}

    private CatAnimator() {}

    public static void animate(VillagePeopleModel<?> model, VillagePeopleState vp) {
        float age = vp.ageInTicks;
        float walkPos = vp.walkAnimationPos;
        float walkSpeed = AnimationMath.clamp(vp.walkAnimationSpeed, 0.0F, 1.35F);
        float babyFreq = vp.baby ? 1.35F : 1.0F;
        float phase = AnimationMath.seedPhase(vp.entitySeed);

        float lie = AnimationMath.clamp01(vp.catLieDownAmount);
        float lieTail = AnimationMath.clamp01(vp.catLieDownTailAmount);
        float relax = AnimationMath.clamp01(vp.catRelaxAmount);
        boolean curledSleep = vp.sleeping || lie > 0.65F;
        boolean sitting = vp.catSitting && lie < 0.35F;
        boolean crouching = vp.catCrouching && !sitting && lie < 0.25F;
        boolean sprinting = vp.catSprinting && !sitting && lie < 0.25F;
        boolean swimming = vp.inWater && !vp.passenger && lie < 0.25F;

        float breath = AnimationMath.breathWave(age, vp.entitySeed, curledSleep);

        // 1. Torso posture (sitting upright, crouched stalking, curled sleeping, or supple feline walk)
        float bodyY = breath * 0.10F;
        float bodyXRot = 0.0F;
        float bodyZRot = 0.0F;

        if (lie > 0.01F) {
            bodyY += lie * 1.4F;
            bodyXRot += lie * 0.14F;
        } else if (sitting) {
            bodyY += vp.baby ? 1.4F : 2.1F;
            bodyXRot -= 0.56F;
        } else if (crouching) {
            bodyY += vp.baby ? 1.2F : 1.8F;
            bodyXRot += 0.08F;
        } else if (swimming) {
            bodyY += AnimationMath.sin(age * 0.28F + phase) * 0.45F;
        } else {
            float bounce = Math.abs(AnimationMath.cos(walkPos * 0.6662F * babyFreq)) * walkSpeed * (sprinting ? 0.58F : 0.34F);
            bodyY -= bounce;
            bodyXRot += walkSpeed * (sprinting ? 0.10F : 0.04F);
            bodyZRot += AnimationMath.sin(walkPos * 0.6662F * babyFreq) * walkSpeed * 0.06F;
        }
        model.addPos("body", 0.0F, bodyY, 0.0F);
        model.addRot("body", bodyXRot, 0.0F, bodyZRot);

        // 2. Head look, curious tilt, sitting counterbalance, and curled sleep tuck
        float headYaw = vp.headYaw * AnimationMath.DEG_TO_RAD;
        float headPitch = vp.headPitch * AnimationMath.DEG_TO_RAD;
        float headRoll = 0.0F;

        if (lie > 0.01F) {
            headPitch = AnimationMath.lerp(headPitch, 0.38F + breath * 0.03F, lie);
            headYaw = AnimationMath.lerp(headYaw, 0.42F, lie);
            headRoll = AnimationMath.lerp(0.0F, -0.24F, lie);
        } else if (sitting) {
            headPitch += 0.48F;
        } else if (crouching) {
            headPitch -= 0.10F;
        }

        if (!curledSleep && vp.reaction != null && vp.reactionIntensity > 0.01F) {
            switch (vp.reaction) {
                case CURIOUS -> headRoll += ((vp.entitySeed & 1) == 0 ? 1.0F : -1.0F) * 0.22F * vp.reactionIntensity;
                case HAPPY -> headPitch += AnimationMath.sin(vp.reactionProgress * AnimationMath.TWO_PI) * 0.10F * vp.reactionIntensity;
                case ANNOYED -> headPitch -= 0.12F * vp.reactionIntensity;
                default -> {}
            }
        }
        if (vp.hurtProgress > 0.01F) {
            headPitch -= vp.hurtProgress * 0.20F;
        }
        model.addRot("head", headPitch, headYaw, headRoll);

        // 3. Expressive independent ears (curious twitches, alert perk, defensive ear-pin on hurt/hiss)
        float earPin = 0.0F;
        if (vp.hurtProgress > 0.05F) {
            earPin = Math.max(earPin, vp.hurtProgress * 0.65F);
        }
        if (vp.reaction == VillagePeopleState.ReactionKind.ANNOYED && vp.reactionIntensity > 0.05F) {
            earPin = Math.max(earPin, vp.reactionIntensity * 0.72F);
        }
        float twitchWindow = AnimationMath.sin(age * 0.09F + phase);
        float earTwitch = (!curledSleep && twitchWindow > 0.90F)
                ? AnimationMath.sin(age * 1.8F + phase) * 0.24F
                : AnimationMath.sin(age * 0.16F + phase) * 0.04F;
        float sleepEarRelax = lie * 0.18F;
        model.addRot("ear_right", -earPin * 0.45F, 0.0F, earPin * 0.55F + sleepEarRelax + earTwitch);
        model.addRot("ear_left", -earPin * 0.45F, 0.0F, -earPin * 0.55F - sleepEarRelax - earTwitch * 0.65F);

        // 4. Blinking eyes & peaceful closed sleeping lids
        boolean savedSleep = vp.sleeping;
        if (curledSleep) {
            vp.sleeping = true;
        }
        FaceAnimationHelper.BrowLimits limits = vp.baby
                ? FaceAnimationHelper.BrowLimits.LLAMA_BABY
                : FaceAnimationHelper.BrowLimits.LLAMA_ADULT;
        boolean happyPurr = relax > 0.25F || vp.reaction == VillagePeopleState.ReactionKind.HAPPY;
        boolean angryHiss = vp.reaction == VillagePeopleState.ReactionKind.ANNOYED || vp.hurtProgress > 0.1F;
        FaceAnimationHelper.animateFace(model, vp, age, limits, happyPurr, angryHiss);
        vp.sleeping = savedSleep;

        // 5. Two-segment articulated tail (fluid S-curve wave, upright greeting, horizontal sprint, curled sleep wrap)
        float tail1X, tail1Y, tail2X, tail2Y;
        if (lie > 0.01F) {
            float curl = Math.max(lie, lieTail);
            tail1X = AnimationMath.lerp(-0.42F, -0.18F, curl);
            tail1Y = curl * 0.75F + AnimationMath.sin(age * 0.07F + phase) * 0.08F;
            tail2X = AnimationMath.lerp(0.28F, 0.12F, curl);
            tail2Y = curl * 0.95F;
        } else if (sitting) {
            float sway = AnimationMath.sin(age * 0.11F + phase);
            tail1X = 0.26F;
            tail1Y = 0.52F + sway * 0.22F;
            tail2X = 0.18F;
            tail2Y = 0.68F + AnimationMath.sin(age * 0.11F + phase - 0.7F) * 0.30F;
        } else if (sprinting) {
            float wave = AnimationMath.sin(age * 0.55F + phase) * 0.18F;
            tail1X = 0.04F;
            tail1Y = wave;
            tail2X = 0.06F;
            tail2Y = -wave * 1.2F;
        } else if (crouching) {
            float twitch = AnimationMath.sin(age * 0.28F + phase) * 0.28F;
            tail1X = -0.06F;
            tail1Y = twitch * 0.5F;
            tail2X = 0.14F;
            tail2Y = twitch;
        } else {
            float swish = AnimationMath.sin(age * 0.15F + phase);
            float swishLag = AnimationMath.sin(age * 0.15F + phase - 0.85F);
            tail1X = 0.56F - walkSpeed * 0.28F;
            tail1Y = swish * (0.18F + walkSpeed * 0.16F);
            tail2X = 0.34F - walkSpeed * 0.14F;
            tail2Y = swishLag * (0.28F + walkSpeed * 0.22F);
        }
        model.addRot("tail_base", tail1X, tail1Y, 0.0F);
        model.addRot("tail_tip", tail2X, tail2Y, 0.0F);

        // 6. Paws & legs (quadruped feline stride, crouching bend, sitting tuck, curled sleep fold, stretch)
        float rf, lf, rh, lh;
        float frontY = 0.0F;
        float hindY = 0.0F;
        if (lie > 0.01F) {
            rf = -0.95F * lie - relax * 0.32F;
            lf = -0.78F * lie - relax * 0.22F;
            rh = 0.85F * lie;
            lh = 0.72F * lie;
            frontY = lie * 1.0F;
            hindY = lie * 1.2F;
        } else if (sitting) {
            rf = -0.14F;
            lf = -0.14F;
            rh = -1.32F;
            lh = -1.32F;
            hindY = vp.baby ? 1.5F : 2.3F;
        } else if (swimming) {
            float kick = AnimationMath.sin(age * 0.62F + phase) * 0.62F;
            rf = 0.28F + kick;
            lf = 0.28F - kick;
            rh = 0.28F - kick;
            lh = 0.28F + kick;
        } else if (sprinting) {
            float gallop = AnimationMath.cos(walkPos * 0.6662F * babyFreq) * 1.05F * walkSpeed;
            rf = gallop;
            lf = gallop * 0.92F;
            rh = -gallop;
            lh = -gallop * 0.92F;
        } else {
            float amp = crouching ? 0.55F : (vp.baby ? 0.95F : 0.82F);
            float stride = AnimationMath.cos(walkPos * 0.6662F * babyFreq) * amp * walkSpeed;
            rf = stride;
            lh = stride;
            lf = -stride;
            rh = -stride;
            if (crouching) {
                frontY = 0.9F;
                hindY = 0.9F;
            }
        }
        model.addPos("right_front_leg", 0.0F, frontY, 0.0F);
        model.addPos("left_front_leg", 0.0F, frontY, 0.0F);
        model.addPos("right_hind_leg", 0.0F, hindY, 0.0F);
        model.addPos("left_hind_leg", 0.0F, hindY, 0.0F);
        model.addRot("right_front_leg", rf, 0.0F, 0.0F);
        model.addRot("left_front_leg", lf, 0.0F, 0.0F);
        model.addRot("right_hind_leg", rh, 0.0F, 0.0F);
        model.addRot("left_hind_leg", lh, 0.0F, 0.0F);

        // 7. Swinging golden village bell charm on tamed cat collar
        ModelPart bell = model.bone("bell");
        if (bell != null) {
            float jingle = AnimationMath.sin(walkPos * 0.9F * babyFreq) * walkSpeed * 0.34F
                    + AnimationMath.sin(age * 0.16F + phase) * 0.05F;
            bell.xRot += Math.abs(jingle) * 0.5F + (sitting ? 0.45F : 0.0F);
            bell.zRot += jingle;
        }
    }
}
