package com.darkstarworks.villagepeople.animation;

import com.darkstarworks.villagepeople.model.VillagePeopleModel;
import com.darkstarworks.villagepeople.state.VillagePeopleState;
import net.minecraft.client.model.geom.ModelPart;
//? if >=1.21.11 {
import com.darkstarworks.villagepeople.state.VillagePeopleStateHolder;
import net.minecraft.client.renderer.entity.state.CopperGolemRenderState;
//?}

/**
 * Clean-room procedural clockwork animator for Copper Golems (Minecraft 1.21.11+):
 * oxidation-responsive mechanical stride pacing, spinning lightning-rod antenna,
 * rotating back windup gear, chest/button interaction poses, dual-arm item cradling,
 * seated boat/minecart folding, swimming paddle, and blinking patina eyes.
 */
public final class CopperGolemAnimator {
    public static final VillagePeopleModel.Animator<VillagePeopleState> STATE = CopperGolemAnimator::animate;

    //? if >=1.21.11 {
    public static final VillagePeopleModel.Animator<CopperGolemRenderState> INSTANCE =
            (model, state) -> animate(model, VillagePeopleStateHolder.of(state));
    //?}

    private CopperGolemAnimator() {}

    public static void animate(VillagePeopleModel<?> model, VillagePeopleState vp) {
        float age = vp.ageInTicks;
        float walkPos = vp.walkAnimationPos;
        float walkSpeed = AnimationMath.clamp(vp.walkAnimationSpeed, 0.0F, 1.25F);
        float phase = AnimationMath.seedPhase(vp.entitySeed);

        VillagePeopleState.CopperOxidation oxidation = vp.copperOxidation != null
                ? vp.copperOxidation
                : VillagePeopleState.CopperOxidation.UNAFFECTED;
        VillagePeopleState.CopperAction action = vp.copperAction != null
                ? vp.copperAction
                : VillagePeopleState.CopperAction.IDLE;
        float pace = oxidation.speedScale();

        boolean seated = vp.passenger;
        boolean swimming = vp.inWater && !seated;
        boolean interacting = action != VillagePeopleState.CopperAction.IDLE;
        boolean carrying = vp.holdingItem;

        // 1. Root mechanical stomp bounce / seated drop / buoyant swim bob
        float rootY = 0.0F;
        if (seated) {
            rootY += vp.vehicleKind == VillagePeopleState.VehicleKind.BOAT ? 1.5F : 1.0F;
        } else if (swimming) {
            rootY += AnimationMath.sin(age * 0.24F + phase) * 0.55F;
        } else {
            float stomp = Math.abs(AnimationMath.cos(walkPos * 0.85F)) * walkSpeed * 0.55F * pace;
            rootY -= stomp;
        }
        model.addPos("root", 0.0F, rootY, 0.0F);

        // 2. Chassis clockwork hum, waddle roll, and chest-interaction forward lean
        float hum = AnimationMath.sin(age * 0.14F * pace + phase) * 0.02F;
        float bodyLean;
        float bodyRoll = 0.0F;
        if (seated) {
            bodyLean = -0.04F;
        } else if (action == VillagePeopleState.CopperAction.GETTING_ITEM
                || action == VillagePeopleState.CopperAction.GETTING_NO_ITEM) {
            bodyLean = 0.22F + AnimationMath.sin(age * 0.55F) * 0.05F;
        } else if (action == VillagePeopleState.CopperAction.DROPPING_ITEM
                || action == VillagePeopleState.CopperAction.DROPPING_NO_ITEM) {
            bodyLean = 0.16F + AnimationMath.sin(age * 0.45F) * 0.04F;
        } else {
            bodyLean = walkSpeed * 0.14F + hum + (carrying ? -0.04F : 0.0F);
            bodyRoll = AnimationMath.sin(walkPos * 0.85F) * walkSpeed * 0.11F * pace;
        }
        model.addRot("body", bodyLean, 0.0F, bodyRoll);

        // 3. Head look + mechanical curiosity tilt + hurt recoil
        float headYaw = vp.headYaw * AnimationMath.DEG_TO_RAD;
        float headPitch = (vp.headPitch * AnimationMath.DEG_TO_RAD) - bodyLean * 0.6F + hum * 0.5F;
        float headRoll = 0.0F;
        if (vp.copperIdleSpinning) {
            headRoll += AnimationMath.sin(age * 0.35F + phase) * 0.16F * pace;
        } else if (interacting) {
            headPitch += action == VillagePeopleState.CopperAction.GETTING_NO_ITEM ? -0.14F : 0.18F;
            headRoll += AnimationMath.sin(age * 0.48F) * 0.10F;
        }
        if (vp.reaction == VillagePeopleState.ReactionKind.CURIOUS && vp.reactionIntensity > 0.01F) {
            headRoll += 0.18F * vp.reactionIntensity;
        }
        if (vp.hurtProgress > 0.01F) {
            headPitch -= vp.hurtProgress * 0.22F;
        }
        model.addRot("head", headPitch, headYaw, headRoll);
        model.addRot("nose", hum * 0.6F, 0.0F, 0.0F);

        // 4. Spinning lightning-rod antenna (bursts during idle spin, chest sorting, or excitement)
        ModelPart antenna = model.bone("antenna");
        if (antenna != null) {
            float spinRate = 0.06F * pace;
            if (vp.copperIdleSpinning) {
                spinRate = 0.58F * pace;
            } else if (interacting || carrying) {
                spinRate = 0.28F * pace;
            } else if (vp.reaction != VillagePeopleState.ReactionKind.NONE && vp.reactionIntensity > 0.05F) {
                spinRate = 0.42F * pace;
            }
            // Periodic short whirring idle bursts even when CopperGolemState is IDLE
            float burstCycle = AnimationMath.sin(age * 0.035F + phase);
            float burst = burstCycle > 0.84F ? (burstCycle - 0.84F) * 4.5F * pace : 0.0F;
            antenna.yRot += (age * spinRate) + AnimationMath.sin(age * 0.35F + phase) * burst;
            antenna.zRot += AnimationMath.sin(walkPos * 0.85F) * walkSpeed * 0.08F;
        }

        // 5. Rotating clockwork windup gear on the back chassis
        ModelPart gearBack = model.bone("gear_back");
        if (gearBack != null) {
            float gearAngle = (age * 0.08F + walkPos * 0.45F) * pace;
            gearBack.zRot += gearAngle;
        }

        // 6. Mechanical blinking eyelids & eye tracking
        FaceAnimationHelper.animateFace(
                model, vp, age, FaceAnimationHelper.BrowLimits.GOLEM, carrying, vp.hurtProgress > 0.1F
        );

        // 7. Articulated riveted copper arms (chest reach / button press / item cradle / clockwork swing)
        float rArmX, lArmX;
        float rArmZ = 0.06F;
        float lArmZ = -0.06F;
        if (swimming) {
            float paddle = AnimationMath.sin(age * 0.50F + phase) * 0.55F;
            rArmX = -1.10F + paddle;
            lArmX = -1.10F - paddle;
            rArmZ = 0.22F;
            lArmZ = -0.22F;
        } else if (action == VillagePeopleState.CopperAction.GETTING_ITEM
                || action == VillagePeopleState.CopperAction.GETTING_NO_ITEM) {
            float reach = -1.35F + AnimationMath.sin(age * 0.65F) * 0.22F;
            rArmX = reach;
            lArmX = reach - 0.10F;
            rArmZ = -0.10F;
            lArmZ = 0.10F;
        } else if (action == VillagePeopleState.CopperAction.DROPPING_ITEM
                || action == VillagePeopleState.CopperAction.DROPPING_NO_ITEM) {
            float press = -0.92F + AnimationMath.sin(age * 0.55F) * 0.18F;
            rArmX = press;
            lArmX = press;
            rArmZ = -0.08F;
            lArmZ = 0.08F;
        } else if (carrying) {
            float carryBob = AnimationMath.sin(walkPos * 0.85F) * walkSpeed * 0.08F;
            rArmX = -0.96F + carryBob;
            lArmX = -0.96F - carryBob;
            rArmZ = -0.14F;
            lArmZ = 0.14F;
        } else {
            float swing = AnimationMath.cos(walkPos * 0.85F) * 0.92F * walkSpeed * pace;
            rArmX = swing + hum * 1.4F;
            lArmX = -swing - hum * 1.4F;
            if (vp.copperIdleSpinning) {
                rArmZ += 0.24F * pace;
                lArmZ -= 0.24F * pace;
            }
        }
        model.addRot("right_arm", rArmX, 0.0F, rArmZ);
        model.addRot("left_arm", lArmX, 0.0F, lArmZ);

        // 8. Stomping copper boots
        ModelPart rightLeg = model.bone("right_leg");
        ModelPart leftLeg = model.bone("left_leg");
        float rLegX, lLegX;
        if (seated) {
            rLegX = -1.18F;
            lLegX = -1.18F;
        } else if (swimming) {
            float kick = AnimationMath.sin(age * 0.56F + phase) * 0.45F;
            rLegX = 0.25F + kick;
            lLegX = 0.25F - kick;
        } else {
            float stride = AnimationMath.cos(walkPos * 0.85F) * 0.85F * walkSpeed * pace;
            rLegX = -stride;
            lLegX = stride;
        }
        if (rightLeg != null) {
            rightLeg.xRot += rLegX;
            if (seated && vp.vehicleKind == VillagePeopleState.VehicleKind.MINECART) {
                rightLeg.yScale *= 0.78F;
            }
        }
        if (leftLeg != null) {
            leftLeg.xRot += lLegX;
            if (seated && vp.vehicleKind == VillagePeopleState.VehicleKind.MINECART) {
                leftLeg.yScale *= 0.78F;
            }
        }
    }
}
