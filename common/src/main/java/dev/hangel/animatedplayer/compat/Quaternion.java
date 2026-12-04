package dev.hangel.animatedplayer.compat;

/** Rotation quaternion (i, j, k, r). */
public final class Quaternion {
    final float i;
    final float j;
    final float k;
    final float r;

    public Quaternion(Vector3f axis, float angle, boolean degrees) {
        if (degrees) {
            angle *= (float) Math.PI / 180.0F;
        }
        float s = (float) Math.sin(angle / 2.0F);
        this.i = axis.x() * s;
        this.j = axis.y() * s;
        this.k = axis.z() * s;
        this.r = (float) Math.cos(angle / 2.0F);
    }
}
