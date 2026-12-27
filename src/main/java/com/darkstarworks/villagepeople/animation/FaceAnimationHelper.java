package com.darkstarworks.villagepeople.animation;

import com.darkstarworks.villagepeople.VillagePeople;
import com.darkstarworks.villagepeople.model.VillagePeopleModel;
import com.darkstarworks.villagepeople.state.VillagePeopleState;
import net.minecraft.client.model.geom.ModelPart;

/**
 * Clean-room facial animation helper driving blinking, closed sleeping eyes, eye tracking,
 * hurt wincing, and strictly clamped baby eyebrows across all articulated v1 mobs.
 */
public final class FaceAnimationHelper {
    private FaceAnimationHelper() {}

    public record BrowLimits(float minY, float maxY, float maxTiltRad) {
        public static final BrowLimits ADULT = new BrowLimits(-0.70F, 0.45F, 0.28F);
        public static final BrowLimits BABY = new BrowLimits(-0.32F, 0.22F, 0.16F);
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

        // 1. Eyelid closure: sleeping forces closed; hurt winces; otherwise natural blinking
        float closeAmount;
        if (vp.sleeping) {
            closeAmount = 1.0F;
        } else {
            float blink = AnimationMath.blinkEnvelope(ageInTicks, vp.entitySeed);
            float wince = vp.hurtProgress * 0.85F;
            closeAmount = AnimationMath.clamp01(Math.max(blink, wince));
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

        // 2. Eye tracking (clamped tightly to eye socket bounds; hidden while eyes are closed)
        float maxPupilX = vp.baby ? 0.30F : 0.42F;
        float maxPupilY = vp.baby ? 0.20F : 0.30F;
        float px = -AnimationMath.clamp(vp.eyeTargetX, -1.0F, 1.0F) * maxPupilX;
        float py = AnimationMath.clamp(vp.eyeTargetY, -1.0F, 1.0F) * maxPupilY;
        boolean pupilsVisible = closeAmount < 0.72F;

        applyPupil(model.bone("left_pupil"), px, py, pupilsVisible);
        applyPupil(model.bone("right_pupil"), px, py, pupilsVisible);

        // 3. Eyebrows (with strict baby clamping so brows never clip into foreheads/hats/eyes)
        float browDy = 0.0F;
        float furrow = 0.0F; // positive = stern V shape, negative = raised worried/friendly arc

        if (vp.sleeping) {
            browDy = 0.10F;
            furrow = 0.0F;
        } else if (vp.hurtProgress > 0.05F) {
            browDy = 0.28F * vp.hurtProgress;
            furrow = 0.24F * vp.hurtProgress;
        } else if (vp.panicking) {
            browDy = -0.50F;
            furrow = -0.22F;
        } else if (sternMood || vp.unhappy || vp.aggressive) {
            browDy = 0.24F;
            furrow = 0.22F;
        } else if (gentleMood || vp.trading) {
            browDy = -0.22F;
            furrow = -0.10F;
        } else {
            // Subtle glance-coupled brow lift when looking up
            browDy = AnimationMath.clamp(vp.eyeTargetY * 0.16F, -0.18F, 0.12F);
        }

        browDy = AnimationMath.clamp(browDy, browLimits.minY(), browLimits.maxY());
        furrow = AnimationMath.clamp(furrow, -browLimits.maxTiltRad(), browLimits.maxTiltRad());

        // Asymmetric personality micro-offset for zombie villagers
        float zombieTilt = vp.mobKind == VillagePeopleState.MobKind.ZOMBIE_VILLAGER ? 0.09F : 0.0F;

        ModelPart leftBrow = model.bone("left_eyebrow");
        if (leftBrow != null) {
            leftBrow.y += browDy;
            leftBrow.zRot += AnimationMath.clamp(-furrow - zombieTilt, -browLimits.maxTiltRad(), browLimits.maxTiltRad());
        }
        ModelPart rightBrow = model.bone("right_eyebrow");
        if (rightBrow != null) {
            rightBrow.y += browDy + (zombieTilt * 1.4F);
            rightBrow.zRot += AnimationMath.clamp(furrow - zombieTilt, -browLimits.maxTiltRad(), browLimits.maxTiltRad());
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
