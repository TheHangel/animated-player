package dev.hangel.animatedplayer.compat;

public final class Vector4f {
    private float x;
    private float y;
    private float z;
    private float w;

    public float x() {
        return this.x;
    }

    public float y() {
        return this.y;
    }

    public float z() {
        return this.z;
    }

    public void set(float x, float y, float z, float w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
    }

    public void transform(Matrix4f m) {
        float nx = m.m00 * this.x + m.m01 * this.y + m.m02 * this.z + m.m03 * this.w;
        float ny = m.m10 * this.x + m.m11 * this.y + m.m12 * this.z + m.m13 * this.w;
        float nz = m.m20 * this.x + m.m21 * this.y + m.m22 * this.z + m.m23 * this.w;
        float nw = m.m30 * this.x + m.m31 * this.y + m.m32 * this.z + m.m33 * this.w;
        this.set(nx, ny, nz, nw);
    }
}
