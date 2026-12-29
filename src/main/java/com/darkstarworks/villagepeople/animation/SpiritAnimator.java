package com.darkstarworks.villagepeople.animation;

import com.darkstarworks.villagepeople.model.VillagePeopleModel;
import com.darkstarworks.villagepeople.state.VillagePeopleState;
import net.minecraft.client.model.geom.ModelPart;
//? if >=1.21.11 {
import com.darkstarworks.villagepeople.state.VillagePeopleStateHolder;
import net.minecraft.client.renderer.entity.state.AllayRenderState;
import net.minecraft.client.renderer.entity.state.VexRenderState;
//?}

/**
 * Clean-room procedural animator for winged flying spirit mobs (Vex & Allay):
 * buoyant hover bobbing, speed-scaled flight tilt, rapid twin-tier wing-beat flutter,
 * Vex charging lunge with raised weapon arm, Allay dancing sway, celebratory 360-degree spin,
 * dual-arm item cradling, and compact clamped facial expressions.
 */
public final class SpiritAnimator {
    public static final VillagePeopleModel.Animator<VillagePeopleState> VEX_STATE =
            (model, vp) -> animate(model, vp, false);
    public static final VillagePeopleModel.Animator<VillagePeopleState> ALLAY_STATE =
            (model, vp) -> animate(model, vp, true);

    //? if >=1.21.11 {
    public static final VillagePeopleModel.Animator<VexRenderState> VEX =
            (model, state) -> animate(model, VillagePeopleStateHolder.of(state), false);
    public static final VillagePeopleModel.Animator<AllayRenderState> ALLAY =
            (model, state) -> animate(model, VillagePeopleStateHolder.of(state), true);
    //?}

    private SpiritAnimator() {}

    public static void animate(VillagePeopleModel<?> model, VillagePeopleState vp, boolean isAllay) {
        float age = vp.ageInTicks;
        float walkSpeed = AnimationMath.clamp(vp.walkAnimationSpeed, 0.0F, 1.25F);
        float phase = AnimationMath.seedPhase(vp.entitySeed);

        boolean charging = !isAllay && vp.vexCharging;
        boolean dancing = isAllay && vp.allayDancing;
        boolean spinning = isAllay && vp.allaySpinning;
        float holdProgress = isAllay ? AnimationMath.clamp01(vp.allayHoldingProgress) : 0.0F;
        if (isAllay && vp.holdingItem && holdProgress < 0.01F) {
            holdProgress = 1.0F;
        }

        // 1. Buoyant hover bobbing on root
        float hoverFreq = charging ? 0.34F : (dancing ? 0.36F : 0.18F);
        float hoverAmp = charging ? 0.45F : (dancing ? 0.95F : 0.72F);
        float hoverY = AnimationMath.sin(age * hoverFreq + phase) * hoverAmp;
        model.addPos("root", 0.0F, hoverY, 0.0F);

        // 2. Body flight tilt, dancing sway, and Allay celebratory 360-degree spin
        float bodyPitch = 0.12F + walkSpeed * 0.38F;
        float bodyYaw = 0.0F;
        float bodyRoll = AnimationMath.sin(age * 0.16F + phase) * 0.04F;

        if (charging) {
            bodyPitch += 0.32F;
            bodyRoll += AnimationMath.sin(age * 0.75F) * 0.07F;
        } else if (dancing) {
            bodyPitch = 0.06F + AnimationMath.sin(age * 0.36F) * 0.10F;
            bodyRoll = AnimationMath.sin(age * 0.32F + phase) * 0.24F;
            bodyYaw += AnimationMath.cos(age * 0.32F + phase) * 0.18F;
        }
        if (spinning) {
            bodyYaw += AnimationMath.clamp01(vp.allaySpinningProgress) * AnimationMath.TWO_PI;
        }

        model.addRot("body", bodyPitch, bodyYaw, bodyRoll);

        // Trailing wispy spirit tail lags slightly behind flight & hover motion
        ModelPart tail = model.bone("spirit_tail_r1");
        if (tail != null) {
            tail.xRot += walkSpeed * 0.28F + (charging ? 0.22F : 0.0F)
                    + AnimationMath.sin(age * 0.24F + phase) * 0.10F;
        }

        // 3. Head look + playful dance tilt + hurt recoil
        float headYaw = vp.headYaw * AnimationMath.DEG_TO_RAD;
        float headPitch = (vp.headPitch * AnimationMath.DEG_TO_RAD) - bodyPitch * 0.68F;
        float headRoll = 0.0F;
        if (dancing) {
            headRoll = -bodyRoll * 0.55F + AnimationMath.sin(age * 0.44F + phase) * 0.14F;
        }
        if (vp.hurtProgress > 0.01F) {
            headPitch -= vp.hurtProgress * 0.22F;
        }
        model.addRot("head", headPitch, headYaw, headRoll);

        ModelPart hairWisp = model.bone("hair_wisp_r1");
        if (hairWisp != null) {
            hairWisp.xRot += walkSpeed * 0.24F + AnimationMath.sin(age * 0.28F + phase) * 0.09F;
        }

        // 4. Compact expressive face (BABY limits keep brows cleanly inside the 5.6px spirit head)
        FaceAnimationHelper.animateFace(model, vp, age, FaceAnimationHelper.BrowLimits.BABY, isAllay, !isAllay);

        // 5. Arms (Vex combat charge lunge vs Allay dual-arm item cradle & dance wave)
        ModelPart rightArm = model.bone("right_arm");
        ModelPart leftArm = model.bone("left_arm");
        float rArmX;
        float lArmX;
        float rArmZ;
        float lArmZ;
        float rArmY = 0.0F;
        float lArmY = 0.0F;

        if (isAllay) {
            float idleArm = -0.18F + AnimationMath.sin(age * 0.20F + phase) * 0.08F;
            float cradleX = -1.08F + AnimationMath.sin(age * 0.24F + phase) * 0.06F;
            rArmX = AnimationMath.lerp(idleArm, cradleX, holdProgress);
            lArmX = AnimationMath.lerp(idleArm, cradleX, holdProgress);
            rArmY = AnimationMath.lerp(0.0F, -0.36F, holdProgress);
            lArmY = AnimationMath.lerp(0.0F, 0.36F, holdProgress);
            rArmZ = AnimationMath.lerp(0.18F, -0.10F, holdProgress);
            lArmZ = AnimationMath.lerp(-0.18F, 0.10F, holdProgress);
            if (dancing) {
                float wave = AnimationMath.sin(age * 0.42F + phase) * 0.38F;
                rArmX += -0.45F + wave;
                lArmX += -0.45F - wave;
                rArmZ += 0.28F;
                lArmZ -= 0.28F;
            }
        } else if (charging) {
            float lungeSweep = AnimationMath.sin(vp.attackAnim * (float) Math.PI) * 0.95F;
            // Raised charging arms are inverted along Y (xRot < -PI/2), so negative Z angles right_arm outward
            if (vp.mainArmRight) {
                rArmX = -2.35F + lungeSweep;
                lArmX = -1.75F;
                rArmZ = -0.26F;
                lArmZ = 0.28F;
            } else {
                lArmX = -2.35F + lungeSweep;
                rArmX = -1.75F;
                lArmZ = 0.26F;
                rArmZ = -0.28F;
            }
        } else {
            float floatArm = -0.38F + walkSpeed * 0.18F + AnimationMath.sin(age * 0.22F + phase) * 0.10F;
            rArmX = floatArm;
            lArmX = floatArm;
            rArmZ = 0.22F;
            lArmZ = -0.22F;
        }

        if (rightArm != null) {
            rightArm.xRot += rArmX;
            rightArm.yRot += rArmY;
            rightArm.zRot += rArmZ;
        }
        if (leftArm != null) {
            leftArm.xRot += lArmX;
            leftArm.yRot += lArmY;
            leftArm.zRot += lArmZ;
        }

        // 6. Rapid twin-tier wing-beat flutter (faster when charging or darting)
        float wingFreq = charging ? 1.55F : (isAllay ? 1.05F + walkSpeed * 0.45F : 1.15F + walkSpeed * 0.50F);
        float wingAmp = charging ? 0.62F : (0.42F + walkSpeed * 0.16F);
        float flap = AnimationMath.cos(age * wingFreq + phase) * wingAmp;

        ModelPart rightWing = model.bone("right_wing");
        ModelPart leftWing = model.bone("left_wing");
        if (rightWing != null) {
            rightWing.yRot += flap;
            rightWing.zRot += flap * 0.22F;
        }
        if (leftWing != null) {
            leftWing.yRot -= flap;
            leftWing.zRot -= flap * 0.22F;
        }

        // 7. Gentle breathing pulse on Allay glowing heart core
        ModelPart core = model.bone("emissive_core");
        if (core != null) {
            float pulse = 1.0F + AnimationMath.sin(age * (dancing ? 0.45F : 0.22F) + phase) * 0.08F;
            core.xScale = pulse;
            core.yScale = pulse;
            core.zScale = pulse;
        }
    }
}
