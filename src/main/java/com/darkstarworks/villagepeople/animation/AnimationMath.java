package com.darkstarworks.villagepeople.animation;

/** Shared maths for all animations. */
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

    /** Give each mob its own timing, so they never move in sync. */
    public static float seedPhase(int seed) {
        return ((seed & 0xFFFF) / 65536.0F) * TWO_PI;
    }

    /** Return how far the eyes are closed, from 0 (open) to 1 (closed). */
    public static float blinkEnvelope(float ageInTicks, int seed) {
        // Blink every 4.6 to 7.6 seconds.
        float period = 92.0F + ((seed & 0x3F) * 0.95F);
        float offset = ((seed >>> 6) & 0xFF) * 0.73F;
        float shifted = ageInTicks + offset;
        int cycleIndex = (int) Math.floor(shifted / period);
        float localTick = shifted - (cycleIndex * period);

        float primary = singleBlinkPulse(localTick, 2.2F, 1.0F, 3.0F);

        // Blink twice now and then.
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

    /** Breathe slower while asleep. */
    public static float breathWave(float ageInTicks, int seed, boolean sleeping) {
        float freq = sleeping ? 0.055F : 0.095F;
        float phase = seedPhase(seed);
        float raw = sin(ageInTicks * freq + phase);
        return raw + 0.14F * sin(2.0F * (ageInTicks * freq + phase));
    }
}
