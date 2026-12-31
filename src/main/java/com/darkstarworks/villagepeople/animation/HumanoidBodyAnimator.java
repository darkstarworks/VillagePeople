package com.darkstarworks.villagepeople.animation;

import com.darkstarworks.villagepeople.VillagePeople;
import com.darkstarworks.villagepeople.model.VillagePeopleModel;
import com.darkstarworks.villagepeople.state.VillagePeopleState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
//? if >=1.21.11 {
import com.darkstarworks.villagepeople.state.VillagePeopleStateHolder;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
//?}

import java.util.Set;

/** Animate villagers, zombie villagers, wandering traders and witches. */
public final class HumanoidBodyAnimator {
    public static final VillagePeopleModel.Animator<VillagePeopleState> VILLAGER_STATE =
            (model, vp) -> animate(model, vp, Style.VILLAGER);
    public static final VillagePeopleModel.Animator<VillagePeopleState> ZOMBIE_VILLAGER_STATE =
            (model, vp) -> animate(model, vp, Style.ZOMBIE_VILLAGER);
    public static final VillagePeopleModel.Animator<VillagePeopleState> WANDERING_TRADER_STATE =
            (model, vp) -> animate(model, vp, Style.WANDERING_TRADER);
    public static final VillagePeopleModel.Animator<VillagePeopleState> WITCH_STATE =
            (model, vp) -> animate(model, vp, Style.WITCH);
    public static final VillagePeopleModel.Animator<VillagePeopleState> VILLAGER_BIOME_STATE =
            (model, vp) -> animateBiomeGear(model, vp, Style.VILLAGER);
    public static final VillagePeopleModel.Animator<VillagePeopleState> ZOMBIE_VILLAGER_BIOME_STATE =
            (model, vp) -> animateBiomeGear(model, vp, Style.ZOMBIE_VILLAGER);

    //? if >=1.21.11 {
    public static final VillagePeopleModel.Animator<LivingEntityRenderState> VILLAGER =
            (model, state) -> animate(model, VillagePeopleStateHolder.of(state), Style.VILLAGER);
    public static final VillagePeopleModel.Animator<LivingEntityRenderState> ZOMBIE_VILLAGER =
            (model, state) -> animate(model, VillagePeopleStateHolder.of(state), Style.ZOMBIE_VILLAGER);
    public static final VillagePeopleModel.Animator<LivingEntityRenderState> WANDERING_TRADER =
            (model, state) -> animate(model, VillagePeopleStateHolder.of(state), Style.WANDERING_TRADER);
    public static final VillagePeopleModel.Animator<LivingEntityRenderState> WITCH =
            (model, state) -> animate(model, VillagePeopleStateHolder.of(state), Style.WITCH);
    public static final VillagePeopleModel.Animator<LivingEntityRenderState> VILLAGER_BIOME =
            (model, state) -> animateBiomeGear(model, VillagePeopleStateHolder.of(state), Style.VILLAGER);
    public static final VillagePeopleModel.Animator<LivingEntityRenderState> ZOMBIE_VILLAGER_BIOME =
            (model, state) -> animateBiomeGear(model, VillagePeopleStateHolder.of(state), Style.ZOMBIE_VILLAGER);
    //?}

    public enum Style {
        VILLAGER,
        ZOMBIE_VILLAGER,
        WANDERING_TRADER,
        WITCH
    }

    private static final Set<String> PROFESSIONS_WITH_HATS = Set.of(
            "armorer", "butcher", "farmer", "fisherman", "fletcher", "librarian", "mason", "shepherd", "toolsmith"
    );
    private static final String[] ARMOR_BONES = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};

    private HumanoidBodyAnimator() {}

    /** Hide the biome hat of a villager whose job already has one. */
    private static void animateBiomeGear(VillagePeopleModel<?> model, VillagePeopleState vp, Style style) {
        animate(model, vp, style);
        if (!vp.baby && PROFESSIONS_WITH_HATS.contains(vp.profession) && VillagePeople.config().enableProfessionGear) {
            hide(model, "head");
        }
    }

    /** Remember how the game poses this mob, so our body can stay inside its armor. */
    public static void captureArmorPose(HumanoidModel<?> posed, VillagePeopleState vp) {
        ModelPart[] parts = {posed.head, posed.body, posed.rightArm, posed.leftArm, posed.rightLeg, posed.leftLeg};
        for (int i = 0; i < parts.length; i++) {
            ModelPart part = parts[i];
            PartPose rest = part.getInitialPose();
            int at = i * 6;
            //? if >=1.21.11 {
            vp.armorPose[at] = part.x - rest.x();
            vp.armorPose[at + 1] = part.y - rest.y();
            vp.armorPose[at + 2] = part.z - rest.z();
            //?} else {
            /*vp.armorPose[at] = part.x - rest.x;
            vp.armorPose[at + 1] = part.y - rest.y;
            vp.armorPose[at + 2] = part.z - rest.z;
            *///?}
            vp.armorPose[at + 3] = part.xRot;
            vp.armorPose[at + 4] = part.yRot;
            vp.armorPose[at + 5] = part.zRot;
        }
    }

    private static void applyArmorPose(VillagePeopleModel<?> model, VillagePeopleState vp) {
        for (int i = 0; i < ARMOR_BONES.length; i++) {
            int at = i * 6;
            model.addPos(ARMOR_BONES[i], vp.armorPose[at], vp.armorPose[at + 1], vp.armorPose[at + 2]);
            model.addRot(ARMOR_BONES[i], vp.armorPose[at + 3], vp.armorPose[at + 4], vp.armorPose[at + 5]);
        }
        if (vp.shrunkAdult) {
            scale(model.bone("root"), 0.5F);
            scale(model.bone("head"), 1.5F);
            return;
        }
        ModelPart body = model.bone("body");
        if (vp.baby && body != null) {
            // Baby armor is thinner than our baby body.
            body.xScale *= 0.92F;
            body.zScale *= 0.72F;
        }
    }

    /** Hide clothes and hats that would stick out through worn items. */
    private static void hideCoveredGear(VillagePeopleModel<?> model, VillagePeopleState vp) {
        boolean wearerItself = model.hasBone("right_leg");
        if (wearerItself) {
            return;
        }
        if (vp.wearsHeadItem) {
            hide(model, "head");
        }
        if (vp.wearsChestItem) {
            hide(model, "body");
        }
    }

    private static void scale(ModelPart part, float factor) {
        if (part != null) {
            part.xScale *= factor;
            part.yScale *= factor;
            part.zScale *= factor;
        }
    }

    private static void hide(VillagePeopleModel<?> model, String bone) {
        ModelPart part = model.bone(bone);
        if (part != null) {
            part.visible = false;
        }
    }

    public static void animate(VillagePeopleModel<?> model, VillagePeopleState vp, Style style) {
        hideCoveredGear(model, vp);
        if (vp.followArmorPose) {
            applyArmorPose(model, vp);
            FaceAnimationHelper.animateFace(model, vp, vp.ageInTicks, vp.baby && !vp.shrunkAdult
                    ? FaceAnimationHelper.BrowLimits.BABY
                    : FaceAnimationHelper.BrowLimits.ADULT, false, true);
            return;
        }

        float age = vp.ageInTicks;
        float walkPos = vp.walkAnimationPos;
        float walkSpeed = AnimationMath.clamp(vp.walkAnimationSpeed, 0.0F, 1.25F);
        float babyFreq = vp.baby ? 1.45F : 1.0F;

        float breath = AnimationMath.breathWave(age, vp.entitySeed, vp.sleeping);
        float phase = AnimationMath.seedPhase(vp.entitySeed);
        boolean seated = vp.passenger;
        boolean swimming = vp.inWater && !seated && !vp.sleeping;

        // Let baby villagers hop now and then.
        float babyHop = 0.0F;
        if (vp.baby && style == Style.VILLAGER && !vp.sleeping && !seated && !swimming && !vp.panicking && walkSpeed < 0.45F) {
            float hopCycle = AnimationMath.sin(age * 0.045F + phase);
            if (hopCycle > 0.86F) {
                float u = (hopCycle - 0.86F) / 0.14F;
                babyHop = AnimationMath.sin(u * (float) Math.PI);
            }
        }

        float rootY = 0.0F;
        float rootPitch = 0.0F;
        if (seated) {
            // Zombies ride lower, so lift them until their feet clear the minecart floor.
            boolean lowInCart = style == Style.ZOMBIE_VILLAGER && vp.vehicleKind == VillagePeopleState.VehicleKind.MINECART;
            rootY += vp.vehicleKind == VillagePeopleState.VehicleKind.BOAT ? 1.8F : lowInCart ? -0.4F : 1.2F;
        } else if (swimming) {
            rootY += AnimationMath.sin(age * 0.22F + phase) * 0.65F;
            rootPitch += 0.14F * AnimationMath.clamp01(walkSpeed + 0.35F);
        } else if (!vp.sleeping) {
            float bounce = Math.abs(AnimationMath.cos(walkPos * 0.6662F * babyFreq)) * walkSpeed * (vp.baby ? 0.55F : 0.85F);
            rootY -= bounce + babyHop * 1.15F;
        }
        model.addPos("root", 0.0F, rootY, 0.0F);
        model.addRot("root", rootPitch, 0.0F, 0.0F);

        float torsoLean;
        float torsoSway = 0.0F;
        float torsoBreathY;
        if (vp.sleeping) {
            torsoBreathY = breath * 0.16F;
            torsoLean = breath * 0.015F;
        } else if (seated) {
            torsoLean = -0.05F + breath * 0.015F;
            torsoBreathY = breath * 0.10F;
        } else {
            float panicBoost = vp.panicking ? 0.10F : 0.0F;
            float zombieSlouch = style == Style.ZOMBIE_VILLAGER ? 0.10F : 0.0F;
            torsoLean = zombieSlouch + walkSpeed * 0.18F + panicBoost + breath * 0.02F;
            torsoSway = AnimationMath.sin(walkPos * 0.6662F * babyFreq) * walkSpeed * 0.055F;
            torsoBreathY = breath * 0.12F;
        }

        if (model.hasBone("upper_body")) {
            model.addPos("upper_body", 0.0F, torsoBreathY, 0.0F);
            model.addRot("upper_body", torsoLean, 0.0F, torsoSway);
        } else {
            model.addPos("body", 0.0F, torsoBreathY, 0.0F);
            model.addRot("body", torsoLean, 0.0F, torsoSway);
        }

        float headYaw;
        float headPitch;
        float headRoll = 0.0F;
        VillagePeopleState.ReactionKind reaction = vp.reaction != null
                ? vp.reaction
                : VillagePeopleState.ReactionKind.NONE;
        float reactInt = AnimationMath.clamp01(vp.reactionIntensity);
        float reactProg = AnimationMath.clamp01(vp.reactionProgress);

        if (vp.sleeping) {
            headYaw = 0.0F;
            headPitch = 0.05F + breath * 0.025F;
            headRoll = 0.06F;
        } else {
            headYaw = vp.headYaw * AnimationMath.DEG_TO_RAD;
            headPitch = (vp.headPitch * AnimationMath.DEG_TO_RAD) - torsoLean * 0.72F + breath * 0.022F;
            if (vp.unhappy) {
                headRoll += AnimationMath.sin(age * 0.85F) * 0.24F;
            } else if (vp.trading) {
                headPitch += AnimationMath.sin(age * 0.14F) * 0.045F;
            }
            if (reactInt > 0.01F && reaction != VillagePeopleState.ReactionKind.NONE) {
                switch (reaction) {
                    case HAPPY -> {
                        headPitch += AnimationMath.sin(reactProg * (float) Math.PI * 3.0F) * 0.14F * reactInt;
                        headRoll += AnimationMath.sin(reactProg * AnimationMath.TWO_PI) * 0.06F * reactInt;
                    }
                    case ANNOYED -> {
                        float shake = AnimationMath.sin(reactProg * (float) Math.PI * 4.0F) * reactInt;
                        headYaw += shake * 0.26F;
                        headRoll += shake * 0.12F;
                    }
                    case CURIOUS -> {
                        float tiltDir = (vp.entitySeed & 1) == 0 ? 1.0F : -1.0F;
                        headRoll += tiltDir * 0.16F * reactInt;
                        headPitch -= 0.06F * reactInt;
                    }
                    case TALKING -> {
                        headPitch += AnimationMath.sin(reactProg * AnimationMath.TWO_PI) * 0.065F * reactInt;
                    }
                    case WORKING -> {
                        headPitch += (0.14F + AnimationMath.sin(reactProg * (float) Math.PI * 4.0F) * 0.08F) * reactInt;
                    }
                    case STARTLED -> {
                        headPitch -= 0.10F * reactInt;
                        headYaw += AnimationMath.sin(age * 1.4F) * 0.09F * reactInt;
                    }
                    default -> {}
                }
            }
            if (vp.converting) {
                headRoll += AnimationMath.sin(age * 1.9F) * 0.08F;
                headYaw += AnimationMath.cos(age * 2.3F) * 0.05F;
            }
            if (vp.panicking) {
                headYaw += AnimationMath.sin(age * 0.75F) * 0.10F;
            }
            if (vp.hurtProgress > 0.01F) {
                headPitch -= vp.hurtProgress * 0.18F;
            }
            if (babyHop > 0.01F) {
                float tiltSign = (vp.entitySeed & 2) == 0 ? 1.0F : -1.0F;
                headRoll += tiltSign * 0.16F * babyHop;
                headPitch -= 0.08F * babyHop;
            }
            // Give calm villagers a small habit that fits their job.
            if (!vp.baby && style == Style.VILLAGER && !seated && !swimming && !vp.panicking
                    && !vp.unhappy && walkSpeed < 0.15F && reactInt < 0.05F) {
                float quirkGate = AnimationMath.sin(age * 0.028F + phase * 1.7F);
                float q = quirkGate > 0.55F ? AnimationMath.smoothstep(0.55F, 0.92F, quirkGate) : 0.0F;
                if (q > 0.01F) {
                    String prof = vp.profession != null ? vp.profession : "none";
                    switch (prof) {
                        case "librarian" -> {
                            headPitch += 0.16F * q;
                            headYaw += AnimationMath.sin(age * 0.16F + phase) * 0.10F * q;
                        }
                        case "cleric" -> {
                            headPitch -= 0.10F * q;
                            headRoll += AnimationMath.sin(age * 0.10F + phase) * 0.06F * q;
                        }
                        case "armorer", "weaponsmith", "toolsmith" -> {
                            headPitch += (0.10F + AnimationMath.sin(age * 0.32F + phase) * 0.06F) * q;
                        }
                        case "farmer" -> {
                            headYaw += AnimationMath.sin(age * 0.09F + phase) * 0.18F * q;
                            headPitch -= 0.05F * q;
                        }
                        case "cartographer" -> {
                            headRoll += 0.14F * q;
                            headPitch += 0.08F * q;
                        }
                        case "nitwit" -> {
                            headRoll += AnimationMath.sin(age * 0.11F + phase) * 0.14F * q;
                            headPitch += AnimationMath.cos(age * 0.08F + phase) * 0.07F * q;
                        }
                        default -> {}
                    }
                }
            }
        }
        model.addRot("head", headPitch, headYaw, headRoll);

        if (model.hasBone("nose")) {
            float noseX;
            float noseZ = 0.0F;
            if (style == Style.WITCH && (vp.drinkingPotion || vp.holdingItem)) {
                noseX = -0.32F + AnimationMath.sin(age * 0.55F) * 0.08F;
                noseZ = AnimationMath.cos(age * 0.65F) * 0.14F;
            } else {
                noseX = vp.unhappy ? AnimationMath.sin(age * 1.1F) * 0.08F : breath * 0.015F;
                if (!vp.sleeping && reactInt > 0.01F) {
                    switch (reaction) {
                        case HAPPY -> noseX -= Math.abs(AnimationMath.sin(reactProg * (float) Math.PI * 3.0F)) * 0.12F * reactInt;
                        case ANNOYED -> noseZ += AnimationMath.sin(reactProg * (float) Math.PI * 4.0F) * 0.12F * reactInt;
                        case TALKING -> noseX -= Math.abs(AnimationMath.sin(reactProg * (float) Math.PI * 3.0F)) * 0.16F * reactInt;
                        case CURIOUS -> noseX -= 0.06F * reactInt;
                        default -> {}
                    }
                }
            }
            model.addRot("nose", noseX, 0.0F, noseZ);
        }

        ModelPart hat = model.bone("hat");
        if (hat != null && !vp.sleeping) {
            float hatBounce = AnimationMath.sin(walkPos * 0.6662F * babyFreq) * walkSpeed * 0.06F
                    + AnimationMath.sin(age * 0.12F + AnimationMath.seedPhase(vp.entitySeed)) * 0.025F;
            hat.xRot += (vp.drinkingPotion ? -0.10F : 0.0F) + hatBounce;
            hat.zRot += AnimationMath.cos(walkPos * 0.6662F * babyFreq) * walkSpeed * 0.05F;
        }

        FaceAnimationHelper.BrowLimits browLimits = vp.baby
                ? FaceAnimationHelper.BrowLimits.BABY
                : FaceAnimationHelper.BrowLimits.ADULT;
        boolean stern = style == Style.ZOMBIE_VILLAGER || style == Style.WITCH || vp.unhappy;
        FaceAnimationHelper.animateFace(model, vp, age, browLimits, vp.trading, stern);

        animateArms(model, vp, style, age, walkPos, walkSpeed, babyFreq, breath, swimming, seated);

        animateLegs(model, vp, age, walkPos, walkSpeed, babyFreq, swimming, seated);

        animateSecondaryGear(model, vp, age, walkPos, walkSpeed, babyFreq, breath, swimming);
    }

    private static void animateArms(
            VillagePeopleModel<?> model,
            VillagePeopleState vp,
            Style style,
            float age,
            float walkPos,
            float walkSpeed,
            float babyFreq,
            float breath,
            boolean swimming,
            boolean seated
    ) {
        if (style == Style.ZOMBIE_VILLAGER) {
            float baseRaise = -1.42F;
            float shamble = AnimationMath.sin(age * 0.09F + AnimationMath.seedPhase(vp.entitySeed)) * 0.06F;
            float strideSwing = AnimationMath.cos(walkPos * 0.6662F * babyFreq) * 0.22F * walkSpeed;
            float attackBoost = vp.aggressive ? -0.18F : 0.0F;
            if (vp.sleeping) {
                model.addRot("right_arm", -0.20F, 0.0F, 0.08F);
                model.addRot("left_arm", -0.20F, 0.0F, -0.08F);
            } else if (swimming) {
                float paddle = AnimationMath.sin(age * 0.42F) * 0.45F;
                model.addRot("right_arm", -1.25F + paddle, 0.0F, 0.22F);
                model.addRot("left_arm", -1.25F - paddle, 0.0F, -0.22F);
            } else {
                float curingTremor = vp.converting ? AnimationMath.sin(age * 2.1F) * 0.07F : 0.0F;
                model.addRot("right_arm", baseRaise + attackBoost + strideSwing + shamble + curingTremor, 0.0F, 0.07F + breath * 0.03F);
                model.addRot("left_arm", baseRaise + attackBoost - strideSwing - shamble - curingTremor, 0.0F, -0.07F - breath * 0.03F);
            }
            return;
        }

        ModelPart arms = model.bone("arms");
        if (arms != null) {
            float armPitch;
            float armRoll = 0.0F;
            if (vp.sleeping) {
                armPitch = 0.14F + breath * 0.02F;
            } else if (style == Style.WITCH && vp.drinkingPotion) {
                armPitch = -0.38F + AnimationMath.sin(age * 0.35F) * 0.06F;
            } else if (swimming) {
                armPitch = -0.32F + AnimationMath.sin(age * 0.45F) * 0.16F;
                armRoll = AnimationMath.cos(age * 0.45F) * 0.08F;
            } else if (vp.panicking) {
                armPitch = -0.45F + AnimationMath.sin(age * 0.9F) * 0.12F;
                armRoll = AnimationMath.sin(walkPos * 0.6662F * babyFreq) * 0.10F;
            } else if (seated) {
                armPitch = 0.08F + breath * 0.02F;
            } else {
                armPitch = breath * 0.025F - walkSpeed * 0.08F;
                armRoll = AnimationMath.sin(walkPos * 0.6662F * babyFreq) * walkSpeed * 0.05F;
            }
            arms.xRot += armPitch;
            arms.zRot += armRoll;
        }
    }

    private static void animateLegs(
            VillagePeopleModel<?> model,
            VillagePeopleState vp,
            float age,
            float walkPos,
            float walkSpeed,
            float babyFreq,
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

        if (vp.sleeping) {
            rX = 0.04F;
            lX = -0.04F;
            rZ = 0.03F;
            lZ = -0.03F;
        } else if (seated) {
            float seatPitch = switch (vp.vehicleKind) {
                case BOAT -> -1.34F;
                case MINECART -> vp.mobKind == VillagePeopleState.MobKind.ZOMBIE_VILLAGER ? -1.48F : -1.26F;
                default -> -1.18F;
            };
            float splay = vp.vehicleKind == VillagePeopleState.VehicleKind.BOAT ? 0.24F : 0.15F;
            float settle = AnimationMath.sin(age * 0.12F + AnimationMath.seedPhase(vp.entitySeed)) * 0.03F;
            rX = seatPitch + settle;
            lX = seatPitch - settle;
            rY = splay;
            lY = -splay;
            rZ = 0.06F;
            lZ = -0.06F;
        } else if (swimming) {
            float kickAmp = 0.42F + AnimationMath.clamp01(walkSpeed) * 0.30F;
            float kickPhase = age * (vp.baby ? 0.68F : 0.54F) + AnimationMath.seedPhase(vp.entitySeed);
            float kick = AnimationMath.sin(kickPhase) * kickAmp;
            rX = 0.22F + kick;
            lX = 0.22F - kick;
            rZ = 0.06F;
            lZ = -0.06F;
        } else {
            float strideAmp = vp.baby ? 0.68F : 0.58F;
            float swing = AnimationMath.cos(walkPos * 0.6662F * babyFreq) * strideAmp * walkSpeed;
            rX = swing;
            lX = -swing;
        }

        if (rightLeg != null) {
            rightLeg.xRot += rX;
            rightLeg.yRot += rY;
            rightLeg.zRot += rZ;
            if (seated && vp.vehicleKind == VillagePeopleState.VehicleKind.MINECART) {
                rightLeg.yScale *= 0.58F;
            }
        }
        if (leftLeg != null) {
            leftLeg.xRot += lX;
            leftLeg.yRot += lY;
            leftLeg.zRot += lZ;
            if (seated && vp.vehicleKind == VillagePeopleState.VehicleKind.MINECART) {
                leftLeg.yScale *= 0.58F;
            }
        }
    }

    private static void animateSecondaryGear(
            VillagePeopleModel<?> model,
            VillagePeopleState vp,
            float age,
            float walkPos,
            float walkSpeed,
            float babyFreq,
            float breath,
            boolean swimming
    ) {
        ModelPart cloak = model.bone("cloak");
        if (cloak != null && !vp.sleeping) {
            float flutter = AnimationMath.sin(age * 0.18F + AnimationMath.seedPhase(vp.entitySeed)) * 0.04F;
            cloak.xRot += (walkSpeed * 0.34F) + (swimming ? 0.22F : 0.0F) + flutter;
        }

        ModelPart backpack = model.bone("backpack");
        if (backpack != null && !vp.sleeping) {
            float bounce = Math.abs(AnimationMath.sin(walkPos * 0.6662F * babyFreq)) * walkSpeed * 0.35F;
            backpack.y += bounce;
            backpack.xRot += walkSpeed * 0.06F;
        }

        ModelPart lantern = model.bone("lantern");
        if (lantern != null && !vp.sleeping) {
            float swayX = AnimationMath.sin(walkPos * 0.6662F * babyFreq) * walkSpeed * 0.28F
                    + AnimationMath.sin(age * 0.14F + AnimationMath.seedPhase(vp.entitySeed)) * 0.06F;
            float swayZ = AnimationMath.cos(walkPos * 0.6662F * babyFreq) * walkSpeed * 0.22F;
            lantern.xRot += swayX;
            lantern.zRot += swayZ;
        }

        ModelPart pouch = model.bone("pouch");
        if (pouch != null && !vp.sleeping) {
            pouch.zRot += AnimationMath.sin(walkPos * 0.6662F * babyFreq) * walkSpeed * 0.14F;
        }
        ModelPart apron = model.bone("apron");
        if (apron != null && !vp.sleeping) {
            apron.xRot -= walkSpeed * 0.12F + Math.abs(breath) * 0.015F;
        }
    }
}
