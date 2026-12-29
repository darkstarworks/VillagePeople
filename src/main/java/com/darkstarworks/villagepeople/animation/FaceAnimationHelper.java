package com.darkstarworks.villagepeople.animation;

import com.darkstarworks.villagepeople.VillagePeople;
import com.darkstarworks.villagepeople.model.VillagePeopleModel;
import com.darkstarworks.villagepeople.state.VillagePeopleState;
import net.minecraft.client.model.geom.ModelPart;

/**
 * Clean-room facial animation helper driving blinking, closed sleeping eyes, socket-clamped
 * eye tracking, hurt wincing, sound/interaction reactions (happy squint, curious cocked brow,
 * annoyed furrow, talking cadence, focused work, raid-sweat startle), and strictly clamped
 * baby eyebrows across all articulated VillagePeople mobs.
 */
public final class FaceAnimationHelper {
    private FaceAnimationHelper() {}

    public record BrowLimits(float minY, float maxY, float maxTiltRad) {
        public static final BrowLimits ADULT = new BrowLimits(-0.72F, 0.48F, 0.30F);
        public static final BrowLimits BABY = new BrowLimits(-0.34F, 0.24F, 0.17F);
        public static final BrowLimits GOLEM = new BrowLimits(-0.55F, 0.45F, 0.22F);
        public static final BrowLimits LLAMA_ADULT = new BrowLimits(-0.45F, 0.30F, 0.18F);
        public static final BrowLimits LLAMA_BABY = new BrowLimits(-0.24F, 0.18F, 0.12F);
    }

    public static void animateFace(
            VillagePeopleModel<?> model,
            VillagePeopleState vp,
            float ageInTicks,
            BrowLimits browLimits,
            boolean gentleMood,
            boolean sternMood
    ) {
        if (!VillagePeople.config().enableFaceAnimations) {
            // Keep eyes cleanly open at rest when procedural facial animation is toggled off
            applyEyelid(model.bone("left_eyelid"), 0.0F);
            applyEyelid(model.bone("right_eyelid"), 0.0F);
            return;
        }

        float phase = AnimationMath.seedPhase(vp.entitySeed);
        VillagePeopleState.ReactionKind reaction = vp.reaction != null
                ? vp.reaction
                : VillagePeopleState.ReactionKind.NONE;
        float r = AnimationMath.clamp01(vp.reactionIntensity);
        float rp = AnimationMath.clamp01(vp.reactionProgress);

        // 1. Eyelid closure: sleeping forces closed; hurt winces; sound/event reactions squint warmly/grumpily
        float closeAmount;
        if (vp.sleeping) {
            closeAmount = 1.0F;
        } else {
            float blink = AnimationMath.blinkEnvelope(ageInTicks, vp.entitySeed);
            float wince = vp.hurtProgress * 0.85F;
            float expressionSquint = 0.0F;
            if (r > 0.01F) {
                expressionSquint = switch (reaction) {
                    case HAPPY -> 0.36F * r;
                    case ANNOYED -> 0.28F * r;
                    case WORKING -> 0.18F * r;
                    default -> 0.0F;
                };
            }
            closeAmount = AnimationMath.clamp01(Math.max(Math.max(blink, wince), expressionSquint));
        }

        applyEyelid(model.bone("left_eyelid"), closeAmount);
        applyEyelid(model.bone("right_eyelid"), closeAmount);

        // Optional emissive eyes bone scales shut cleanly with eyelids
        ModelPart emissiveEyes = model.bone("emissive_eyes");
        if (emissiveEyes != null) {
            if (closeAmount > 0.78F) {
                emissiveEyes.visible = false;
            } else {
                emissiveEyes.yScale = Math.max(0.15F, 1.0F - closeAmount * 0.9F);
            }
        }

        // 2. Eye tracking (tightly clamped to eye socket bounds; compact 1px-tall eyes on villagers/traders)
        boolean compactEye = vp.mobKind == VillagePeopleState.MobKind.VILLAGER
                || vp.mobKind == VillagePeopleState.MobKind.WANDERING_TRADER;
        float maxPupilX = compactEye
                ? (vp.baby ? 0.30F : 0.38F)
                : (vp.baby ? 0.30F : 0.42F);
        float maxPupilY = compactEye
                ? (vp.baby ? 0.08F : 0.11F)
                : (vp.baby ? 0.20F : 0.30F);

        float saccadeX = 0.0F;
        float saccadeY = 0.0F;
        if (!vp.sleeping) {
            if ((reaction == VillagePeopleState.ReactionKind.STARTLED && r > 0.05F) || vp.panicking) {
                float panicScale = Math.max(r, vp.panicking ? 0.75F : 0.0F);
                saccadeX = AnimationMath.sin(ageInTicks * 1.15F + phase) * 0.65F * panicScale;
                saccadeY = AnimationMath.cos(ageInTicks * 0.95F + phase) * 0.25F * panicScale;
            } else if (reaction == VillagePeopleState.ReactionKind.WORKING && r > 0.05F) {
                saccadeY = 0.45F * r;
            } else {
                saccadeX = AnimationMath.sin(ageInTicks * 0.055F + phase) * 0.08F;
            }
        }

        float px = -AnimationMath.clamp(vp.eyeTargetX + saccadeX, -1.0F, 1.0F) * maxPupilX;
        float py = AnimationMath.clamp(vp.eyeTargetY + saccadeY, -1.0F, 1.0F) * maxPupilY;
        boolean pupilsVisible = closeAmount < 0.72F;

        applyPupil(model.bone("left_pupil"), px, py, pupilsVisible);
        applyPupil(model.bone("right_pupil"), px, py, pupilsVisible);

        // 3. Independent Left/Right Eyebrows (supporting symmetric moods + curious asymmetric cocked brow!)
        float leftDy = 0.0F;
        float rightDy = 0.0F;
        float leftTilt = 0.0F;  // negative = outer down / inner down (furrow), positive = raised arch
        float rightTilt = 0.0F; // positive = stern furrow on right_brow

        if (vp.sleeping) {
            leftDy = 0.10F;
            rightDy = 0.10F;
        } else if (vp.hurtProgress > 0.05F) {
            float dy = 0.28F * vp.hurtProgress;
            float furrow = 0.24F * vp.hurtProgress;
            leftDy = dy;
            rightDy = dy;
            leftTilt = -furrow;
            rightTilt = furrow;
        } else if (r > 0.01F && reaction != VillagePeopleState.ReactionKind.NONE) {
            switch (reaction) {
                case HAPPY -> {
                    float lift = -0.26F * r;
                    float arch = -0.14F * r;
                    leftDy = lift;
                    rightDy = lift;
                    leftTilt = -arch;
                    rightTilt = arch;
                }
                case ANNOYED -> {
                    float dy = 0.34F * r;
                    float furrow = 0.26F * r;
                    leftDy = dy;
                    rightDy = dy;
                    leftTilt = -furrow;
                    rightTilt = furrow;
                }
                case CURIOUS -> {
                    // Classic inquisitive villager "hrmm?" — one eyebrow cocked high, the other thoughtful
                    boolean flipSide = (vp.entitySeed & 1) != 0;
                    float highDy = -0.44F * r;
                    float lowDy = 0.14F * r;
                    if (flipSide) {
                        leftDy = highDy;
                        rightDy = lowDy;
                        leftTilt = 0.14F * r;
                        rightTilt = 0.10F * r;
                    } else {
                        rightDy = highDy;
                        leftDy = lowDy;
                        rightTilt = -0.14F * r;
                        leftTilt = -0.10F * r;
                    }
                }
                case TALKING -> {
                    float pulse = Math.abs(AnimationMath.sin(rp * AnimationMath.TWO_PI));
                    float dy = -0.24F * pulse * r;
                    leftDy = dy;
                    rightDy = dy * 0.85F;
                    leftTilt = 0.08F * pulse * r;
                    rightTilt = -0.08F * pulse * r;
                }
                case WORKING -> {
                    float dy = 0.18F * r;
                    float furrow = 0.14F * r;
                    leftDy = dy;
                    rightDy = dy;
                    leftTilt = -furrow;
                    rightTilt = furrow;
                }
                case STARTLED -> {
                    float dy = -0.58F * r;
                    float worry = -0.22F * r;
                    leftDy = dy;
                    rightDy = dy;
                    leftTilt = -worry;
                    rightTilt = worry;
                }
                default -> {}
            }
        } else if (vp.panicking) {
            leftDy = -0.50F;
            rightDy = -0.50F;
            leftTilt = 0.22F;
            rightTilt = -0.22F;
        } else if (sternMood || vp.unhappy || vp.aggressive) {
            leftDy = 0.24F;
            rightDy = 0.24F;
            leftTilt = -0.22F;
            rightTilt = 0.22F;
        } else if (gentleMood || vp.trading) {
            // Attentive friendly trading look with subtle inquisitive asymmetry
            leftDy = -0.18F;
            rightDy = -0.28F;
            leftTilt = 0.08F;
            rightTilt = -0.12F;
        } else {
            // Relaxed resting personality nuance per entity seed + gentle glance-coupled lift
            float seedBias = (((vp.entitySeed >>> 8) & 0xF) / 15.0F - 0.5F);
            float glance = AnimationMath.clamp(vp.eyeTargetY * 0.14F, -0.14F, 0.10F);
            leftDy = glance + seedBias * 0.12F;
            rightDy = glance + seedBias * 0.12F;
            float restingTilt = seedBias * 0.07F;
            leftTilt = -restingTilt;
            rightTilt = restingTilt;
        }

        // Asymmetric personality micro-offset for zombie villagers
        float zombieTilt = vp.mobKind == VillagePeopleState.MobKind.ZOMBIE_VILLAGER ? 0.09F : 0.0F;

        ModelPart leftBrow = model.bone("left_eyebrow");
        if (leftBrow != null) {
            leftBrow.y += AnimationMath.clamp(leftDy, browLimits.minY(), browLimits.maxY());
            leftBrow.zRot += AnimationMath.clamp(leftTilt - zombieTilt, -browLimits.maxTiltRad(), browLimits.maxTiltRad());
        }
        ModelPart rightBrow = model.bone("right_eyebrow");
        if (rightBrow != null) {
            rightBrow.y += AnimationMath.clamp(rightDy + (zombieTilt * 1.4F), browLimits.minY(), browLimits.maxY());
            rightBrow.zRot += AnimationMath.clamp(rightTilt - zombieTilt, -browLimits.maxTiltRad(), browLimits.maxTiltRad());
        }
    }

    private static void applyEyelid(ModelPart eyelid, float closeAmount) {
        if (eyelid == null) {
            return;
        }
        if (closeAmount <= 0.02F) {
            eyelid.visible = false;
            return;
        }
        eyelid.visible = true;
        // Eyelids pivot at the top edge of the eye socket and stretch downward to cover the eye cleanly
        eyelid.yScale = AnimationMath.clamp(closeAmount, 0.08F, 1.0F);
    }

    private static void applyPupil(ModelPart pupil, float dx, float dy, boolean visible) {
        if (pupil == null) {
            return;
        }
        pupil.visible = visible;
        if (visible) {
            pupil.x += dx;
            pupil.y += dy;
        }
    }
}
