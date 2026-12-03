package dev.hangel.animatedplayer;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Mod constants. Everything happens client side (entry points in the neoforge and fabric projects); settings: config.ModSettings. */
public final class AnimatedPlayer {
    public static final String MODID = "animatedplayer";
    public static final Logger LOGGER = LogManager.getLogger();

    public static long clientTick;

    private AnimatedPlayer() {
    }
}
