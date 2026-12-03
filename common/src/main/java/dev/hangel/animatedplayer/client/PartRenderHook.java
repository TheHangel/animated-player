package dev.hangel.animatedplayer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Draws a model in place of its root ModelPart (Model#renderToBuffer is final and only draws the root):
 * set on the root of the mod's models, called by MixinModelPart.
 */
@FunctionalInterface
public interface PartRenderHook {
    /** True when drawn; false to let the part draw itself. */
    boolean render(PoseStack poseStack, VertexConsumer consumer, int light, int overlay, int color);

    /** Implemented on ModelPart by MixinModelPart. */
    interface Holder {
        void animatedplayer$setHook(PartRenderHook hook);
    }
}
