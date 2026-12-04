package dev.hangel.animatedplayer.compat;

public final class Vector3f {
    public static final Vector3f XP = new Vector3f(1.0F, 0.0F, 0.0F);
    public static final Vector3f YP = new Vector3f(0.0F, 1.0F, 0.0F);
    public static final Vector3f ZP = new Vector3f(0.0F, 0.0F, 1.0F);

    private float x;
    private float y;
    private float z;

    public Vector3f() {
    }

    public Vector3f(float x, float y, float z) {
        this.set(x, y, z);
    }

    public float x() {
        return this.x;
    }

    public float y() {
        return this.y;
    }

    public float z() {
        return this.z;
    }

    public void set(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public void transform(Matrix3f m) {
        float nx = m.m00 * this.x + m.m01 * this.y + m.m02 * this.z;
        float ny = m.m10 * this.x + m.m11 * this.y + m.m12 * this.z;
        float nz = m.m20 * this.x + m.m21 * this.y + m.m22 * this.z;
        this.set(nx, ny, nz);
    }

    public Quaternion rotation(float radians) {
        return new Quaternion(this, radians, false);
    }

    public Quaternion rotationDegrees(float degrees) {
        return new Quaternion(this, degrees, true);
    }
}
