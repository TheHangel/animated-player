package dev.hangel.animatedplayer.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Vector3f;

/** Entity vertex output with a packed ARGB color, on the 1.20.1 float-color vertex API. */
final class Vertices {
    private Vertices() {
    }

    static void normal(PoseStack.Pose pose, float x, float y, float z, Vector3f dest) {
        pose.normal().transform(dest.set(x, y, z));
    }

    static void put(VertexConsumer consumer, float x, float y, float z, int color, float u, float v, int overlay, int light,
                    float nx, float ny, float nz) {
        consumer.vertex(x, y, z, (color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F,
                (color >>> 24) / 255.0F, u, v, overlay, light, nx, ny, nz);
    }
}
