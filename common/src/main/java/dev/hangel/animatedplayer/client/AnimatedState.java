package dev.hangel.animatedplayer.client;

import net.minecraft.client.player.AbstractClientPlayer;

/**
 * What the mod adds to the player render state (implemented by MixinAvatarRenderState): models are posed from the
 * render state, later than the entity is read, so the state carries what the animation needs.
 */
public interface AnimatedState {
    /** The player being drawn, or null (another avatar, such as a mannequin: drawn the vanilla way). */
    AbstractClientPlayer animatedplayer$getPlayer();

    void animatedplayer$setPlayer(AbstractClientPlayer player);

    float animatedplayer$getPartialTick();

    void animatedplayer$setPartialTick(float partialTick);

    /** Drawn the vanilla way (see ClientProxy#useVanilla), decided when the state is extracted. */
    boolean animatedplayer$isVanilla();

    void animatedplayer$setVanilla(boolean vanilla);

    /** Pose inputs of the settings screen preview, which has no entity; null for a real player. */
    Preview animatedplayer$getPreview();

    void animatedplayer$setPreview(Preview preview);

    record Preview(PlayerData data, boolean vanilla, int foodLevel, float limbSwing, float limbSwingAmount, float ageInTicks,
                   float netHeadYaw, float headPitch, float partialTick, float attackTime, boolean holdingItem) {
    }
}
