package dev.hangel.animatedplayer.compat;

import java.nio.FloatBuffer;

/** 4x4 matrix, mRC = row R, column C (column vectors, translation in the last column). */
public final class Matrix4f {
    float m00 = 1.0F, m01, m02, m03;
    float m10, m11 = 1.0F, m12, m13;
    float m20, m21, m22 = 1.0F, m23;
    float m30, m31, m32, m33 = 1.0F;

    public Matrix4f() {
    }

    public Matrix4f(Matrix4f o) {
        this.set(o);
    }

    void set(Matrix4f o) {
        this.m00 = o.m00; this.m01 = o.m01; this.m02 = o.m02; this.m03 = o.m03;
        this.m10 = o.m10; this.m11 = o.m11; this.m12 = o.m12; this.m13 = o.m13;
        this.m20 = o.m20; this.m21 = o.m21; this.m22 = o.m22; this.m23 = o.m23;
        this.m30 = o.m30; this.m31 = o.m31; this.m32 = o.m32; this.m33 = o.m33;
    }

    /** this = this * (rotation of q) */
    void rotate(Matrix3f r) {
        float a00 = this.m00 * r.m00 + this.m01 * r.m10 + this.m02 * r.m20;
        float a01 = this.m00 * r.m01 + this.m01 * r.m11 + this.m02 * r.m21;
        float a02 = this.m00 * r.m02 + this.m01 * r.m12 + this.m02 * r.m22;
        float a10 = this.m10 * r.m00 + this.m11 * r.m10 + this.m12 * r.m20;
        float a11 = this.m10 * r.m01 + this.m11 * r.m11 + this.m12 * r.m21;
        float a12 = this.m10 * r.m02 + this.m11 * r.m12 + this.m12 * r.m22;
        float a20 = this.m20 * r.m00 + this.m21 * r.m10 + this.m22 * r.m20;
        float a21 = this.m20 * r.m01 + this.m21 * r.m11 + this.m22 * r.m21;
        float a22 = this.m20 * r.m02 + this.m21 * r.m12 + this.m22 * r.m22;
        float a30 = this.m30 * r.m00 + this.m31 * r.m10 + this.m32 * r.m20;
        float a31 = this.m30 * r.m01 + this.m31 * r.m11 + this.m32 * r.m21;
        float a32 = this.m30 * r.m02 + this.m31 * r.m12 + this.m32 * r.m22;
        this.m00 = a00; this.m01 = a01; this.m02 = a02;
        this.m10 = a10; this.m11 = a11; this.m12 = a12;
        this.m20 = a20; this.m21 = a21; this.m22 = a22;
        this.m30 = a30; this.m31 = a31; this.m32 = a32;
    }

    void translate(float x, float y, float z) {
        this.m03 += this.m00 * x + this.m01 * y + this.m02 * z;
        this.m13 += this.m10 * x + this.m11 * y + this.m12 * z;
        this.m23 += this.m20 * x + this.m21 * y + this.m22 * z;
        this.m33 += this.m30 * x + this.m31 * y + this.m32 * z;
    }

    void scale(float x, float y, float z) {
        this.m00 *= x; this.m10 *= x; this.m20 *= x; this.m30 *= x;
        this.m01 *= y; this.m11 *= y; this.m21 *= y; this.m31 *= y;
        this.m02 *= z; this.m12 *= z; this.m22 *= z; this.m32 *= z;
    }

    /** Column-major, as OpenGL takes it (glMultMatrix): buffer[col * 4 + row]. */
    public void store(FloatBuffer buffer) {
        buffer.put(this.m00).put(this.m10).put(this.m20).put(this.m30);
        buffer.put(this.m01).put(this.m11).put(this.m21).put(this.m31);
        buffer.put(this.m02).put(this.m12).put(this.m22).put(this.m32);
        buffer.put(this.m03).put(this.m13).put(this.m23).put(this.m33);
    }
}
