package com.darkstarworks.villagepeople.animation;

import com.darkstarworks.villagepeople.model.VillagePeopleModel;
import com.darkstarworks.villagepeople.state.VillagePeopleState;
import net.minecraft.client.model.geom.ModelPart;
//? if >=1.21.11 {
import com.darkstarworks.villagepeople.state.VillagePeopleStateHolder;
import net.minecraft.client.renderer.entity.state.LlamaRenderState;
//?}

/**
 * Clean-room procedural animator for adult and baby Trader Llamas and their
 * 3D trader saddlebags/pannier packs (including ice_caves biome gear).
 */
public final class TraderLlamaAnimator {
    public static final VillagePeopleModel.Animator<VillagePeopleState> STATE = TraderLlamaAnimator::animate;

    //? if >=1.21.11 {
    public static final VillagePeopleModel.Animator<LlamaRenderState> INSTANCE =
            (model, state) -> animate(model, VillagePeopleStateHolder.of(state));
    //?}

    private TraderLlamaAnimator() {}

    public static void animate(VillagePeopleModel<?> model, VillagePeopleState vp) {
        float age = vp.ageInTicks;
        float walkPos = vp.walkAnimationPos;
        float walkSpeed = AnimationMath.clamp(vp.walkAnimationSpeed, 0.0F, 1.25F);
        float babyFreq = vp.baby ? 1.4F : 1.0F;
        float breath = AnimationMath.breathWave(age, vp.entitySeed, vp.sleeping);
        float phase = AnimationMath.seedPhase(vp.entitySeed);

        boolean seated = vp.passenger;
        boolean swimming = vp.inWater && !seated;

        float bodyBounce = swimming
                ? AnimationMath.sin(age * 0.22F + phase) * 0.55F
                : -Math.abs(AnimationMath.cos(walkPos * 0.6662F * babyFreq)) * walkSpeed * (vp.baby ? 0.35F : 0.55F);
        float bodyLean = walkSpeed * 0.07F + breath * 0.014F;
        float bodyRoll = AnimationMath.sin(walkPos * 0.6662F * babyFreq) * walkSpeed * 0.045F;

        if (model.hasBone("body")) {
            model.addPos("body", 0.0F, bodyBounce + breath * 0.12F, 0.0F);
            model.addRot("body", bodyLean, 0.0F, bodyRoll);
        }

        float headYaw = vp.headYaw * AnimationMath.DEG_TO_RAD;
        float headPitch = vp.headPitch * AnimationMath.DEG_TO_RAD;

        // Spit recoil & defensive ear-pin driven by llama spit/angry sound reactions or aggression
        boolean spitting = vp.reaction == VillagePeopleState.ReactionKind.ANNOYED && vp.reactionIntensity > 0.02F;
        float spitRecoil = 0.0F;
        if (spitting) {
            // Sharp rear-back snap followed by forward spit thrust
            float wave = AnimationMath.sin(vp.reactionProgress * (float) Math.PI * 2.0F);
            spitRecoil = wave * 0.34F * vp.reactionIntensity;
        }

        if (model.hasBone("neck")) {
            float neckNod = AnimationMath.cos(walkPos * 0.6662F * babyFreq) * walkSpeed * 0.11F + breath * 0.025F;
            model.addRot("neck", headPitch * 0.35F + neckNod - spitRecoil * 0.65F, headYaw * 0.45F, 0.0F);
            model.addRot("head", headPitch * 0.65F - neckNod * 0.4F + spitRecoil, headYaw * 0.55F, 0.0F);
        } else {
            model.addRot("head", headPitch + breath * 0.025F + spitRecoil, headYaw, 0.0F);
        }

        float earFlick = AnimationMath.sin(age * 0.16F + phase) * 0.06F;
        float earPin = 0.0F;
        if (vp.hurtProgress > 0.05F) {
            earPin = Math.max(earPin, vp.hurtProgress * 0.45F);
        }
        if (spitting) {
            earPin = Math.max(earPin, vp.reactionIntensity * 0.68F);
        } else if (vp.aggressive) {
            earPin = Math.max(earPin, 0.38F);
        }
        model.addRot("ear_left", -earPin, 0.0F, -earFlick - earPin * 0.35F);
        model.addRot("ear_right", -earPin, 0.0F, earFlick + earPin * 0.35F);

        FaceAnimationHelper.BrowLimits limits = vp.baby
                ? FaceAnimationHelper.BrowLimits.LLAMA_BABY
                : FaceAnimationHelper.BrowLimits.LLAMA_ADULT;
        FaceAnimationHelper.animateFace(model, vp, age, limits, false, vp.hurtProgress > 0.1F || spitting || vp.aggressive);

        float rf, lf, rh, lh;
        if (seated) {
            rf = -0.95F;
            lf = -0.95F;
            rh = 0.85F;
            lh = 0.85F;
        } else if (swimming) {
            float kick = AnimationMath.sin(age * 0.52F + phase) * 0.55F;
            rf = 0.25F + kick;
            lf = 0.25F - kick;
            rh = 0.25F - kick;
            lh = 0.25F + kick;
        } else {
            float amp = vp.baby ? 0.95F : 0.82F;
            float stride = AnimationMath.cos(walkPos * 0.6662F * babyFreq) * amp * walkSpeed;
            rf = stride;
            lh = stride;
            lf = -stride;
            rh = -stride;
        }
        model.addRot("right_front_leg", rf, 0.0F, 0.0F);
        model.addRot("left_front_leg", lf, 0.0F, 0.0F);
        model.addRot("right_hind_leg", rh, 0.0F, 0.0F);
        model.addRot("left_hind_leg", lh, 0.0F, 0.0F);

        ModelPart tail = model.bone("tail");
        if (tail != null) {
            tail.yRot += AnimationMath.sin(age * 0.22F + phase) * (0.14F + walkSpeed * 0.25F);
            tail.xRot += walkSpeed * 0.18F;
        }

        float bagSway = AnimationMath.sin(walkPos * 0.6662F * babyFreq) * walkSpeed * 0.11F;
        float bagBounce = Math.abs(AnimationMath.cos(walkPos * 0.6662F * babyFreq)) * walkSpeed * 0.30F;
        model.addPos("saddlebags", 0.0F, bagBounce, 0.0F);
        model.addRot("left_bag", 0.0F, 0.0F, -bagSway - walkSpeed * 0.05F);
        model.addRot("right_bag", 0.0F, 0.0F, bagSway + walkSpeed * 0.05F);

        ModelPart lantern = model.bone("lantern");
        if (lantern != null) {
            lantern.xRot += AnimationMath.sin(walkPos * 0.6662F * babyFreq) * walkSpeed * 0.24F;
            lantern.zRot += AnimationMath.cos(age * 0.15F + phase) * 0.07F;
        }
    }
}
