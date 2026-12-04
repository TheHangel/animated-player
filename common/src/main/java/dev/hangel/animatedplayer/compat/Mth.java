package dev.hangel.animatedplayer.compat;

import net.minecraft.util.math.MathHelper;

/** The math helpers of later versions the shared code uses (MathHelper names, plus lerp). */
public final class Mth {
    public static final float DEG_TO_RAD = (float) Math.PI / 180.0F;

    private Mth() {
    }

    public static float sin(float value) {
        return MathHelper.sin(value);
    }

    public static float cos(float value) {
        return MathHelper.cos(value);
    }

    public static float sqrt(float value) {
        return MathHelper.sqrt(value);
    }

    public static float clamp(float value, float min, float max) {
        return MathHelper.clamp(value, min, max);
    }

    public static int clamp(int value, int min, int max) {
        return MathHelper.clamp(value, min, max);
    }

    public static float lerp(float delta, float start, float end) {
        return start + delta * (end - start);
    }

    public static float wrapDegrees(float degrees) {
        return MathHelper.wrapDegrees(degrees);
    }
}
