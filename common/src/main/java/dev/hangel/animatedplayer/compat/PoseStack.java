package dev.hangel.animatedplayer.compat;

import java.nio.FloatBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;

/** Matrix stack (position and normal matrices), relative to the current GL modelview. */
public final class PoseStack {
    private final Deque<Pose> poses = new ArrayDeque<>();

    public PoseStack() {
        this.poses.add(new Pose(new Matrix4f(), new Matrix3f()));
    }

    public void translate(double x, double y, double z) {
        this.poses.getLast().pose.translate((float) x, (float) y, (float) z);
    }

    public void scale(float x, float y, float z) {
        Pose pose = this.poses.getLast();
        pose.pose.scale(x, y, z);
        if (x == y && y == z) {
            if (x < 0.0F) {
                pose.normal.scale(-1.0F, -1.0F, -1.0F);
            }
        } else {
            pose.normal.scale(1.0F / x, 1.0F / y, 1.0F / z);
        }
    }

    public void mulPose(Quaternion q) {
        Pose pose = this.poses.getLast();
        Matrix3f rotation = new Matrix3f(q);
        pose.pose.rotate(rotation);
        pose.normal.multiply(rotation);
    }

    public void pushPose() {
        Pose last = this.poses.getLast();
        this.poses.addLast(new Pose(new Matrix4f(last.pose), new Matrix3f(last.normal)));
    }

    public void popPose() {
        this.poses.removeLast();
    }

    public Pose last() {
        return this.poses.getLast();
    }

    private static final FloatBuffer GL_MATRIX = GLAllocation.createDirectFloatBuffer(16);

    /** Applies the current pose to the GL modelview (for vanilla parts and items drawn by vanilla code). */
    public void applyToGl() {
        GL_MATRIX.clear();
        this.last().pose.store(GL_MATRIX);
        GL_MATRIX.flip();
        GlStateManager.multMatrix(GL_MATRIX);
    }

    public static final class Pose {
        private final Matrix4f pose;
        private final Matrix3f normal;

        Pose(Matrix4f pose, Matrix3f normal) {
            this.pose = pose;
            this.normal = normal;
        }

        public Matrix4f pose() {
            return this.pose;
        }

        public Matrix3f normal() {
            return this.normal;
        }
    }
}
