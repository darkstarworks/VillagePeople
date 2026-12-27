package com.darkstarworks.villagepeople.animation;

/**
 * Clean-room procedural math helpers for VillagePeople animations.
 * All waveforms and timing curves are written from first principles.
 */
public final class AnimationMath {
    public static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    public static final float TWO_PI = (float) (Math.PI * 2.0);

    private AnimationMath() {}

    public static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    public static float clamp01(float value) {
        return clamp(value, 0.0F, 1.0F);
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    public static float smoothstep(float edge0, float edge1, float x) {
        float t = clamp01((x - edge0) / (edge1 - edge0));
        return t * t * (3.0F - 2.0F * t);
    }

    public static float wrapDegrees(float degrees) {
        float d = degrees % 360.0F;
        if (d >= 180.0F) {
            d -= 360.0F;
        }
        if (d < -180.0F) {
            d += 360.0F;
        }
        return d;
    }

    public static float sin(float radians) {
        return (float) Math.sin(radians);
    }

    public static float cos(float radians) {
        return (float) Math.cos(radians);
    }

    /**
     * Deterministic per-entity phase in [0, 2*PI) derived from the entity seed.
     */
    public static float seedPhase(int seed) {
        return ((seed & 0xFFFF) / 65536.0F) * TWO_PI;
    }

    /**
     * Deterministic per-entity blinking curve returning 0.0 (fully open) to 1.0 (fully closed).
     * Each mob gets an independent blink cadence (~4.5s to ~7.5s) with occasional quick double-blinks.
     */
    public static float blinkEnvelope(float ageInTicks, int seed) {
        float period = 92.0F + ((seed & 0x3F) * 0.95F); // ~4.6s to ~7.6s at 20 TPS
        float offset = ((seed >>> 6) & 0xFF) * 0.73F;
        float shifted = ageInTicks + offset;
        int cycleIndex = (int) Math.floor(shifted / period);
        float localTick = shifted - (cycleIndex * period);

        float primary = singleBlinkPulse(localTick, 2.2F, 1.0F, 3.0F);

        // Deterministic occasional double-blink (~1 in 5 cycles)
        int hash = (cycleIndex * 0x27D4EB2D) ^ seed;
        float secondary = 0.0F;
        if ((hash & 0x7) == 0) {
            secondary = singleBlinkPulse(localTick - 8.5F, 2.0F, 0.8F, 2.8F);
        }
        return Math.max(primary, secondary);
    }

    private static float singleBlinkPulse(float t, float closeTicks, float holdTicks, float openTicks) {
        if (t <= 0.0F || t >= closeTicks + holdTicks + openTicks) {
            return 0.0F;
        }
        if (t < closeTicks) {
            return smoothstep(0.0F, closeTicks, t);
        }
        if (t < closeTicks + holdTicks) {
            return 1.0F;
        }
        return 1.0F - smoothstep(closeTicks + holdTicks, closeTicks + holdTicks + openTicks, t);
    }

    /**
     * Smooth breathing wave in [-1, 1]; slower and deeper while sleeping.
     */
    public static float breathWave(float ageInTicks, int seed, boolean sleeping) {
        float freq = sleeping ? 0.055F : 0.095F;
        float phase = seedPhase(seed);
        float raw = sin(ageInTicks * freq + phase);
        // Slightly asymmetric exhale hold feels more organic than a pure sine
        return raw + 0.14F * sin(2.0F * (ageInTicks * freq + phase));
    }
}
