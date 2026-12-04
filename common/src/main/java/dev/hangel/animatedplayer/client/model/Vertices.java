package dev.hangel.animatedplayer.client.model;

import dev.hangel.animatedplayer.compat.PoseStack;
import dev.hangel.animatedplayer.compat.VertexConsumer;
import dev.hangel.animatedplayer.compat.Matrix4f;
import dev.hangel.animatedplayer.compat.Vector3f;
import dev.hangel.animatedplayer.compat.Vector4f;

/** Entity vertex output with a packed ARGB color, on the 1.16 vertex API and com.mojang.math. */
final class Vertices {
    private Vertices() {
    }

    static void normal(PoseStack.Pose pose, float x, float y, float z, Vector3f dest) {
        dest.set(x, y, z);
        dest.transform(pose.normal());
    }

    static void transform(Matrix4f matrix, float x, float y, float z, float w, Vector4f dest) {
        dest.set(x, y, z, w);
        dest.transform(matrix);
    }

    static void put(VertexConsumer consumer, float x, float y, float z, int color, float u, float v, int overlay, int light,
                    float nx, float ny, float nz) {
        consumer.vertex(x, y, z, (color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F,
                (color >>> 24) / 255.0F, u, v, overlay, light, nx, ny, nz);
    }

    /** Normal of the triangle (p0, p1, p2) wound as given: (p1 - p0) x (p2 - p0), normalized. */
    static float[] faceNormal(float ax, float ay, float az, float bx, float by, float bz) {
        float nx = ay * bz - az * by;
        float ny = az * bx - ax * bz;
        float nz = ax * by - ay * bx;
        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length > 0.0F) {
            nx /= length;
            ny /= length;
            nz /= length;
        }
        return new float[]{nx, ny, nz};
    }
}
