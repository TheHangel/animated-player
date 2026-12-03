package dev.hangel.animatedplayer.mixin;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.hangel.animatedplayer.client.AnimatedState;
import dev.hangel.animatedplayer.client.ClientProxy;

/**
 * The vanilla player renderer is kept (so layers added by other mods still run) with the mod's model swapped in.
 * The whole-body rotations and offsets vanilla applies for swimming, elytra gliding and sneaking are turned off:
 * the mod animates those poses itself, as in 1.7.10. They are kept when the player is drawn the vanilla way
 * (mod turned off in its settings, or another mod animating the vanilla model).
 */
@Mixin(AvatarRenderer.class)
public abstract class MixinAvatarRenderer {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void animatedplayer$install(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
        ClientProxy.install((AvatarRenderer<?>) (Object) this, context, slim);
    }

    /** What the animation needs from the player, carried by the render state (see AnimatedState). */
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void animatedplayer$extract(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        AnimatedState extra = (AnimatedState) state;
        AbstractClientPlayer player = entity instanceof AbstractClientPlayer p ? p : null;
        extra.animatedplayer$setPlayer(player);
        extra.animatedplayer$setPartialTick(partialTick);
        extra.animatedplayer$setVanilla(player == null || ClientProxy.useVanilla(player));
        extra.animatedplayer$setPreview(null);
    }

    @Redirect(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;isFallFlying:Z"))
    private boolean animatedplayer$noGlideRotation(AvatarRenderState state) {
        return state.isFallFlying && !ClientProxy.animates(state);
    }

    @Redirect(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;swimAmount:F"))
    private float animatedplayer$noSwimRotation(AvatarRenderState state) {
        return ClientProxy.animates(state) ? 0.0F : state.swimAmount;
    }

    @Redirect(method = "getRenderOffset(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)Lnet/minecraft/world/phys/Vec3;",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;isCrouching:Z"))
    private boolean animatedplayer$noSneakOffset(AvatarRenderState state) {
        return state.isCrouching && !ClientProxy.animates(state);
    }

    @Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)Lnet/minecraft/resources/Identifier;",
            at = @At("HEAD"), cancellable = true)
    private void animatedplayer$textureFallback(AvatarRenderState state, CallbackInfoReturnable<Identifier> cir) {
        Identifier texture = ClientProxy.skinOverride(state);
        if (texture != null) {
            cir.setReturnValue(texture);
        }
    }
}
