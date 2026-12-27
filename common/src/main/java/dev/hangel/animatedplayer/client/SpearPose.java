package dev.hangel.animatedplayer.client;

import net.minecraft.util.Ease;
import net.minecraft.util.Mth;
import net.minecraft.world.item.component.KineticWeapon;

/**
 * Spears did not exist in 1.7.10: the arm follows vanilla's spear pose (SpearAnimations), whose timing curves are
 * private there and copied here. The spear itself (raise, sway, thrust, hit feedback) is moved by the vanilla held
 * item layer, which runs on the mod's forearm.
 */
final class SpearPose {
    static final float DEG = (float) Math.PI / 180.0F;

    private SpearPose() {
    }

    static float progress(float time, float start, float end) {
        return Math.clamp(Mth.inverseLerp(time, start, end), 0.0F, 1.0F);
    }

    /** Stab attack, as SpearAnimations#thirdPersonAttackHand: wind-up, thrust, then back to the held pose. */
    static float stabPrepare(float swing) {
        return Ease.inOutSine(progress(swing, 0.0F, 0.05F));
    }

    static float stabAttack(float swing) {
        return Ease.inQuad(progress(swing, 0.05F, 0.2F));
    }

    static float stabRetract(float swing) {
        return Ease.inOutExpo(progress(swing, 0.4F, 1.0F));
    }

    /**
     * Arm rotation added while charging (holding use), as SpearAnimations#thirdPersonHandUse: x, y, z in radians,
     * for the right arm ({@code side} 1) or the left one (-1).
     */
    static float[] chargeOffsets(KineticWeapon weapon, float time, float side) {
        int finishRaisingTick = weapon.delayTicks();
        int finishSwayingTick = weapon.dismountConditions().map(KineticWeapon.Condition::maxDurationTicks).orElse(0) + finishRaisingTick;
        int startSwayingTick = finishSwayingTick - 20;
        int finishLoweringTick = weapon.knockbackConditions().map(KineticWeapon.Condition::maxDurationTicks).orElse(0) + finishRaisingTick;
        int startLoweringTick = finishLoweringTick - 40;
        int finishRaisingBackTick = weapon.damageConditions().map(KineticWeapon.Condition::maxDurationTicks).orElse(0) + finishRaisingTick;
        float raise = progress(time, 0.0F, finishRaisingTick);
        float raiseStart = progress(raise, 0.0F, 0.5F);
        float raiseMiddle = progress(raise, 0.5F, 0.8F);
        float raiseEnd = progress(raise, 0.8F, 1.0F);
        float sway = progress(time, startSwayingTick, finishSwayingTick);
        float lower = Ease.outCubic(Ease.inOutElastic(progress(time - 20.0F, startLoweringTick, finishLoweringTick)));
        float raiseBack = progress(time, finishRaisingBackTick - 5, finishRaisingBackTick);
        float swayIntensity = 2.0F * Ease.outCirc(sway) - 2.0F * Ease.inCirc(raiseBack);
        float swaySlow = Mth.sin(time * 19.0F * DEG) * swayIntensity;
        float swayFast = Mth.sin(time * 30.0F * DEG) * swayIntensity;
        float x = DEG * (-40.0F * raiseStart + 30.0F * raiseMiddle - 20.0F * raiseEnd + 20.0F * lower + 10.0F * raiseBack
                + 0.6F * swaySlow * swayIntensity);
        float y = -side * swayFast * DEG * swayIntensity;
        float z = -side * swaySlow * DEG * swayIntensity * 0.5F;
        return new float[]{x, y, z};
    }
}
