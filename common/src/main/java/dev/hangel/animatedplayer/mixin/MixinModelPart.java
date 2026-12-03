package dev.hangel.animatedplayer.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.hangel.animatedplayer.client.PartRenderHook;

/** Lets the root part of the mod's models draw the animated body instead (see PartRenderHook). */
@Mixin(ModelPart.class)
public abstract class MixinModelPart implements PartRenderHook.Holder {
    @Unique
    private PartRenderHook animatedplayer$hook;

    @Override
    public void animatedplayer$setHook(PartRenderHook hook) {
        this.animatedplayer$hook = hook;
    }

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V", at = @At("HEAD"), cancellable = true)
    private void animatedplayer$render(PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color, CallbackInfo ci) {
        if (this.animatedplayer$hook != null && this.animatedplayer$hook.render(poseStack, buffer, light, overlay, color)) {
            ci.cancel();
        }
    }
}
