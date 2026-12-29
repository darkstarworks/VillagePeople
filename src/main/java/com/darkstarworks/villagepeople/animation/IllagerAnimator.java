package com.darkstarworks.villagepeople.animation;

import com.darkstarworks.villagepeople.model.VillagePeopleModel;
import com.darkstarworks.villagepeople.state.VillagePeopleState;
import net.minecraft.client.model.geom.ModelPart;
//? if >=1.21.11 {
import com.darkstarworks.villagepeople.state.VillagePeopleStateHolder;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
//?}

/**
 * Clean-room procedural animator for Illagers (Pillager, Vindicator, Evoker, Illusioner):
 * seamless switching between crossed calm arms and open dual combat/spellcasting arms,
 * crossbow & bow aiming/charging, axe chopping, arcane channeling tremor, cloak/quiver physics,
 * seated boat/minecart folding, swimming kicks, and stern expressive faces.
 */
public final class IllagerAnimator {
    public static final VillagePeopleModel.Animator<VillagePeopleState> STATE = IllagerAnimator::animate;

    //? if >=1.21.11 {
    public static final VillagePeopleModel.Animator<LivingEntityRenderState> INSTANCE =
            (model, state) -> animate(model, VillagePeopleStateHolder.of(state));
    //?}

    private IllagerAnimator() {}

    public static void animate(VillagePeopleModel<?> model, VillagePeopleState vp) {
        float age = vp.ageInTicks;
        float walkPos = vp.walkAnimationPos;
        float walkSpeed = AnimationMath.clamp(vp.walkAnimationSpeed, 0.0F, 1.25F);
        float breath = AnimationMath.breathWave(age, vp.entitySeed, vp.sleeping);
        float phase = AnimationMath.seedPhase(vp.entitySeed);

        boolean seated = vp.passenger;
        boolean swimming = vp.inWater && !seated && !vp.sleeping;
        VillagePeopleState.IllagerArmPose pose = vp.illagerArmPose != null
                ? vp.illagerArmPose
                : VillagePeopleState.IllagerArmPose.CROSSED;
        boolean casting = vp.castingSpell || pose == VillagePeopleState.IllagerArmPose.SPELLCASTING;

        // 1. Root bounce / seat drop / buoyant swim bob
        float rootY = 0.0F;
        float rootPitch = 0.0F;
        if (seated) {
            rootY += vp.vehicleKind == VillagePeopleState.VehicleKind.BOAT ? 1.8F : 1.2F;
        } else if (swimming) {
            rootY += AnimationMath.sin(age * 0.22F + phase) * 0.65F;
            rootPitch += 0.14F * AnimationMath.clamp01(walkSpeed + 0.35F);
        } else if (!vp.sleeping) {
            rootY -= Math.abs(AnimationMath.cos(walkPos * 0.6662F)) * walkSpeed * 0.85F;
        }
        model.addPos("root", 0.0F, rootY, 0.0F);
        model.addRot("root", rootPitch, 0.0F, 0.0F);

        // Pillager crossbow firing recoil envelope (driven by item.crossbow.shoot sound reaction)
        float crossbowRecoil = 0.0F;
        if (vp.mobKind == VillagePeopleState.MobKind.PILLAGER
                && vp.reaction == VillagePeopleState.ReactionKind.WORKING
                && vp.reactionIntensity > 0.01F
                && vp.reactionProgress < 0.45F) {
            crossbowRecoil = AnimationMath.sin((vp.reactionProgress / 0.45F) * (float) Math.PI) * vp.reactionIntensity;
        }

        // 2. Torso combat lean, breathing, crossbow kickback, and casting arch
        float torsoLean;
        float torsoSway = 0.0F;
        if (seated) {
            torsoLean = -0.05F + breath * 0.015F;
        } else if (casting) {
            torsoLean = -0.10F + AnimationMath.sin(age * 0.9F) * 0.04F;
        } else {
            float combatBoost = (pose == VillagePeopleState.IllagerArmPose.ATTACKING || vp.aggressive) ? 0.12F : 0.0F;
            torsoLean = walkSpeed * 0.18F + combatBoost + breath * 0.02F - crossbowRecoil * 0.14F;
            torsoSway = AnimationMath.sin(walkPos * 0.6662F) * walkSpeed * 0.06F;
        }
        model.addPos("upper_body", 0.0F, breath * 0.12F, crossbowRecoil * 0.35F);
        model.addRot("upper_body", torsoLean, 0.0F, torsoSway);

        // 3. Head look + casting concentration tilt + crossbow kick + hurt recoil
        float headYaw = vp.headYaw * AnimationMath.DEG_TO_RAD;
        float headPitch = (vp.headPitch * AnimationMath.DEG_TO_RAD) - torsoLean * 0.72F + breath * 0.02F - crossbowRecoil * 0.12F;
        float headRoll = 0.0F;
        if (casting) {
            headPitch -= 0.10F;
            headRoll = AnimationMath.sin(age * 0.75F) * 0.05F;
        }
        if (vp.hurtProgress > 0.01F) {
            headPitch -= vp.hurtProgress * 0.18F;
        }
        model.addRot("head", headPitch, headYaw, headRoll);
        model.addRot("nose", breath * 0.015F, 0.0F, 0.0F);

        // 4. Stern expressive face (blinking, eye tracking, deep battle furrow)
        FaceAnimationHelper.animateFace(model, vp, age, FaceAnimationHelper.BrowLimits.ADULT, false, true);

        // 5. Dual-mode arms (crossed at rest vs open dual arms in combat/casting/celebration)
        boolean useCrossed = pose == VillagePeopleState.IllagerArmPose.CROSSED && !casting && !swimming;
        ModelPart crossed = model.bone("arms");
        ModelPart rightArm = model.bone("right_arm");
        ModelPart leftArm = model.bone("left_arm");

        if (crossed != null) {
            crossed.visible = useCrossed;
            if (useCrossed) {
                crossed.xRot += breath * 0.025F - walkSpeed * 0.08F;
                crossed.zRot += AnimationMath.sin(walkPos * 0.6662F) * walkSpeed * 0.05F;
            }
        }
        if (rightArm != null) {
            rightArm.visible = !useCrossed;
        }
        if (leftArm != null) {
            leftArm.visible = !useCrossed;
        }

        if (!useCrossed && rightArm != null && leftArm != null) {
            animateOpenArms(rightArm, leftArm, vp, pose, casting, swimming, age, walkPos, walkSpeed, breath, headYaw, headPitch, crossbowRecoil);
        }

        // Evoker arcane cuff runes flare during spellcasting, stay tucked when calm
        ModelPart cuffR = model.bone("emissive_cuff_r");
        ModelPart cuffL = model.bone("emissive_cuff_l");
        if (cuffR != null) {
            cuffR.visible = casting;
            if (casting) {
                float pulse = 1.0F + AnimationMath.sin(age * 0.9F) * 0.08F;
                cuffR.xScale = pulse;
                cuffR.yScale = pulse;
                cuffR.zScale = pulse;
            }
        }
        if (cuffL != null) {
            cuffL.visible = casting;
            if (casting) {
                float pulse = 1.0F + AnimationMath.sin(age * 0.9F + 1.0F) * 0.08F;
                cuffL.xScale = pulse;
                cuffL.yScale = pulse;
                cuffL.zScale = pulse;
            }
        }

        // 6. Legs (seated boat/minecart, swimming flutter-kick, combat stride)
        animateLegs(model, vp, age, walkPos, walkSpeed, phase, swimming, seated);

        // 7. Secondary gear physics (cloak billow/spellcasting surge, bolt quiver, hip satchel)
        ModelPart cloak = model.bone("cloak");
        if (cloak != null) {
            float flutter = AnimationMath.sin(age * 0.18F + phase) * 0.04F;
            float castBillow = casting ? 0.34F + AnimationMath.sin(age * 0.75F) * 0.12F : 0.0F;
            cloak.xRot += walkSpeed * 0.34F + (swimming ? 0.22F : 0.0F) + castBillow + flutter;
        }
        ModelPart backpack = model.bone("backpack");
        if (backpack != null) {
            backpack.y += Math.abs(AnimationMath.sin(walkPos * 0.6662F)) * walkSpeed * 0.30F;
        }
        ModelPart pouch = model.bone("pouch");
        if (pouch != null) {
            pouch.zRot += AnimationMath.sin(walkPos * 0.6662F) * walkSpeed * 0.14F;
        }
    }

    private static void animateOpenArms(
            ModelPart rightArm,
            ModelPart leftArm,
            VillagePeopleState vp,
            VillagePeopleState.IllagerArmPose pose,
            boolean casting,
            boolean swimming,
            float age,
            float walkPos,
            float walkSpeed,
            float breath,
            float headYaw,
            float headPitch,
            float crossbowRecoil
    ) {
        if (casting) {
            float tremble = AnimationMath.cos(age * 0.6662F) * 0.22F;
            rightArm.xRot += -2.38F + tremble;
            leftArm.xRot += -2.38F - tremble;
            // Raised arms are inverted along Y (xRot < -PI/2), so negative Z opens right_arm outward
            rightArm.zRot += -0.46F - AnimationMath.sin(age * 0.45F) * 0.08F;
            leftArm.zRot += 0.46F + AnimationMath.sin(age * 0.45F) * 0.08F;
            return;
        }
        if (swimming) {
            float paddle = AnimationMath.sin(age * 0.44F) * 0.48F;
            rightArm.xRot += -1.15F + paddle;
            leftArm.xRot += -1.15F - paddle;
            rightArm.zRot += 0.20F;
            leftArm.zRot += -0.20F;
            return;
        }

        switch (pose) {
            case ATTACKING -> {
                float swing = AnimationMath.sin(vp.attackAnim * (float) Math.PI);
                float chop = -2.05F + swing * 1.45F;
                float guard = -0.55F + AnimationMath.cos(walkPos * 0.6662F) * 0.25F * walkSpeed;
                if (vp.mainArmRight) {
                    rightArm.xRot += chop;
                    rightArm.zRot += -0.14F;
                    leftArm.xRot += guard;
                    leftArm.zRot += -0.08F;
                } else {
                    leftArm.xRot += chop;
                    leftArm.zRot += 0.14F;
                    rightArm.xRot += guard;
                    rightArm.zRot += 0.08F;
                }
            }
            case CROSSBOW_HOLD -> {
                float aimX = -1.52F + AnimationMath.clamp(headPitch, -0.75F, 0.75F) - crossbowRecoil * 0.32F;
                float aimY = AnimationMath.clamp(headYaw, -0.85F, 0.85F);
                if (vp.mainArmRight) {
                    rightArm.xRot += aimX;
                    rightArm.yRot += -0.26F + aimY;
                    leftArm.xRot += aimX + 0.08F;
                    leftArm.yRot += 0.62F + aimY;
                } else {
                    leftArm.xRot += aimX;
                    leftArm.yRot += 0.26F + aimY;
                    rightArm.xRot += aimX + 0.08F;
                    rightArm.yRot += -0.62F + aimY;
                }
            }
            case CROSSBOW_CHARGE -> {
                float pull = AnimationMath.clamp01(vp.ticksUsingItem / 25.0F);
                if (vp.mainArmRight) {
                    rightArm.xRot += -0.96F;
                    rightArm.yRot += -0.78F;
                    leftArm.xRot += -0.96F;
                    leftArm.yRot += AnimationMath.lerp(0.85F, 0.25F, pull);
                } else {
                    leftArm.xRot += -0.96F;
                    leftArm.yRot += 0.78F;
                    rightArm.xRot += -0.96F;
                    rightArm.yRot += AnimationMath.lerp(-0.85F, -0.25F, pull);
                }
            }
            case BOW_AND_ARROW -> {
                float aimX = -1.55F + AnimationMath.clamp(headPitch, -0.75F, 0.75F);
                float aimY = AnimationMath.clamp(headYaw, -0.85F, 0.85F) * 0.6F;
                if (vp.mainArmRight) {
                    rightArm.xRot += aimX;
                    rightArm.yRot += -0.06F + aimY;
                    leftArm.xRot += aimX + 0.12F;
                    leftArm.yRot += 0.52F + aimY;
                } else {
                    leftArm.xRot += aimX;
                    leftArm.yRot += 0.06F + aimY;
                    rightArm.xRot += aimX + 0.12F;
                    rightArm.yRot += -0.52F + aimY;
                }
            }
            case CELEBRATING -> {
                float cheer = AnimationMath.sin(age * 0.55F) * 0.35F;
                rightArm.xRot += -2.50F + cheer;
                leftArm.xRot += -2.50F - cheer;
                rightArm.zRot += -0.34F;
                leftArm.zRot += 0.34F;
            }
            default -> {
                float swing = AnimationMath.cos(walkPos * 0.6662F) * 0.72F * walkSpeed;
                rightArm.xRot += -swing + breath * 0.025F;
                leftArm.xRot += swing - breath * 0.025F;
                rightArm.zRot += 0.05F;
                leftArm.zRot += -0.05F;
            }
        }
    }

    private static void animateLegs(
            VillagePeopleModel<?> model,
            VillagePeopleState vp,
            float age,
            float walkPos,
            float walkSpeed,
            float phase,
            boolean swimming,
            boolean seated
    ) {
        ModelPart rightLeg = model.bone("right_leg");
        ModelPart leftLeg = model.bone("left_leg");
        if (rightLeg == null && leftLeg == null) {
            return;
        }
        float rX, rY = 0.0F, rZ = 0.0F;
        float lX, lY = 0.0F, lZ = 0.0F;
        if (seated) {
            float seatPitch = vp.vehicleKind == VillagePeopleState.VehicleKind.BOAT ? -1.34F : -1.24F;
            float splay = vp.vehicleKind == VillagePeopleState.VehicleKind.BOAT ? 0.24F : 0.15F;
            rX = seatPitch;
            lX = seatPitch;
            rY = splay;
            lY = -splay;
            rZ = 0.06F;
            lZ = -0.06F;
        } else if (swimming) {
            float kick = AnimationMath.sin(age * 0.54F + phase) * (0.42F + walkSpeed * 0.28F);
            rX = 0.22F + kick;
            lX = 0.22F - kick;
            rZ = 0.06F;
            lZ = -0.06F;
        } else {
            float swing = AnimationMath.cos(walkPos * 0.6662F) * 0.62F * walkSpeed;
            rX = swing;
            lX = -swing;
        }
        if (rightLeg != null) {
            rightLeg.xRot += rX;
            rightLeg.yRot += rY;
            rightLeg.zRot += rZ;
            if (seated && vp.vehicleKind == VillagePeopleState.VehicleKind.MINECART) {
                rightLeg.yScale *= 0.74F;
            }
        }
        if (leftLeg != null) {
            leftLeg.xRot += lX;
            leftLeg.yRot += lY;
            leftLeg.zRot += lZ;
            if (seated && vp.vehicleKind == VillagePeopleState.VehicleKind.MINECART) {
                leftLeg.yScale *= 0.74F;
            }
        }
    }
}
