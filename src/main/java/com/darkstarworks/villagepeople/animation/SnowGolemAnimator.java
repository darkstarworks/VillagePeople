package com.darkstarworks.villagepeople.animation;

import com.darkstarworks.villagepeople.model.VillagePeopleModel;
import com.darkstarworks.villagepeople.state.VillagePeopleState;
import net.minecraft.client.model.geom.ModelPart;
//? if >=1.21.11 {
import com.darkstarworks.villagepeople.state.VillagePeopleStateHolder;
import net.minecraft.client.renderer.entity.state.SnowGolemRenderState;
//?}

/**
 * Clean-room procedural animator for Snow Golems:
 * bouncy snow-globe stride, fluttering knitted scarf tail, articulated wooden twig arms,
 * seamless 3D carved Jack-o'-Lantern toggle via {@code hasPumpkin}, and expressive blinking
 * carrot-nosed snowman face when sheared.
 */
public final class SnowGolemAnimator {
    public static final VillagePeopleModel.Animator<VillagePeopleState> STATE = SnowGolemAnimator::animate;

    //? if >=1.21.11 {
    public static final VillagePeopleModel.Animator<SnowGolemRenderState> INSTANCE =
            (model, state) -> animate(model, VillagePeopleStateHolder.of(state));
    //?}

    private SnowGolemAnimator() {}

    public static void animate(VillagePeopleModel<?> model, VillagePeopleState vp) {
        float age = vp.ageInTicks;
        float walkPos = vp.walkAnimationPos;
        float walkSpeed = AnimationMath.clamp(vp.walkAnimationSpeed, 0.0F, 1.25F);
        float breath = AnimationMath.breathWave(age * 0.9F, vp.entitySeed, false);
        float phase = AnimationMath.seedPhase(vp.entitySeed);

        // 1. Joyful snow-base hop & waddle
        float hop = -Math.abs(AnimationMath.cos(walkPos * 0.6662F)) * walkSpeed * 0.95F;
        float waddle = AnimationMath.sin(walkPos * 0.6662F) * walkSpeed * 0.085F;
        model.addPos("lower_body", 0.0F, hop, 0.0F);
        model.addRot("lower_body", walkSpeed * 0.05F, 0.0F, waddle);

        // 2. Upper snowball counter-sway & gentle breath bob
        float headYawRad = vp.headYaw * AnimationMath.DEG_TO_RAD;
        float torsoYaw = headYawRad * 0.30F;
        model.addPos("upper_body", 0.0F, breath * 0.14F, 0.0F);
        model.addRot("upper_body", walkSpeed * 0.08F + breath * 0.02F, torsoYaw, -waddle * 0.6F);

        // 3. Head look + pumpkin vs sheared snowman face visibility
        float headPitchRad = vp.headPitch * AnimationMath.DEG_TO_RAD;
        model.addRot("head", headPitchRad + breath * 0.02F, headYawRad * 0.70F, AnimationMath.sin(age * 0.08F + phase) * 0.03F);

        boolean pumpkin = vp.hasPumpkin;
        model.setVisible("pumpkin_head", pumpkin);
        if (pumpkin) {
            // Hide inner snowman face pieces so the carrot nose and eyes never poke through the pumpkin
            model.setVisible("nose", false);
            model.setVisible("left_pupil", false);
            model.setVisible("right_pupil", false);
            model.setVisible("left_eyelid", false);
            model.setVisible("right_eyelid", false);
            model.setVisible("left_eyebrow", false);
            model.setVisible("right_eyebrow", false);
        } else {
            FaceAnimationHelper.animateFace(model, vp, age, FaceAnimationHelper.BrowLimits.ADULT, true, vp.hurtProgress > 0.1F);
            model.addRot("nose", AnimationMath.sin(age * 0.25F + phase) * 0.04F, 0.0F, 0.0F);
        }

        // 4. Fluttering knitted scarf tail
        ModelPart scarfTail = model.bone("scarf_tail");
        if (scarfTail != null) {
            float breeze = AnimationMath.sin(age * 0.22F + phase) * (0.10F + walkSpeed * 0.24F);
            scarfTail.xRot += -(walkSpeed * 0.28F) + breeze * 0.45F;
            scarfTail.zRot += breeze;
        }

        // 5. Articulated wooden twig arms (playful wave + snowball toss recoil)
        float armBob = AnimationMath.sin(age * 0.14F + phase) * 0.08F;
        float strideSwing = AnimationMath.cos(walkPos * 0.6662F) * walkSpeed * 0.42F;
        float toss = AnimationMath.sin(vp.attackAnim * (float) Math.PI) * 0.85F;
        model.addRot("right_arm", -toss + strideSwing * 0.35F, -strideSwing * 0.45F, armBob - toss * 0.3F);
        model.addRot("left_arm", -toss * 0.5F - strideSwing * 0.35F, strideSwing * 0.45F, -armBob + toss * 0.2F);
    }
}
