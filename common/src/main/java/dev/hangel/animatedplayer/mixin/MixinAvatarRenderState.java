package dev.hangel.animatedplayer.mixin;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import dev.hangel.animatedplayer.client.AnimatedState;

@Mixin(AvatarRenderState.class)
public abstract class MixinAvatarRenderState implements AnimatedState {
    @Unique
    private AbstractClientPlayer animatedplayer$player;
    @Unique
    private float animatedplayer$partialTick;
    @Unique
    private boolean animatedplayer$vanilla;
    @Unique
    private AnimatedState.Preview animatedplayer$preview;

    @Override
    public AbstractClientPlayer animatedplayer$getPlayer() {
        return this.animatedplayer$player;
    }

    @Override
    public void animatedplayer$setPlayer(AbstractClientPlayer player) {
        this.animatedplayer$player = player;
    }

    @Override
    public float animatedplayer$getPartialTick() {
        return this.animatedplayer$partialTick;
    }

    @Override
    public void animatedplayer$setPartialTick(float partialTick) {
        this.animatedplayer$partialTick = partialTick;
    }

    @Override
    public boolean animatedplayer$isVanilla() {
        return this.animatedplayer$vanilla;
    }

    @Override
    public void animatedplayer$setVanilla(boolean vanilla) {
        this.animatedplayer$vanilla = vanilla;
    }

    @Override
    public AnimatedState.Preview animatedplayer$getPreview() {
        return this.animatedplayer$preview;
    }

    @Override
    public void animatedplayer$setPreview(AnimatedState.Preview preview) {
        this.animatedplayer$preview = preview;
    }
}
