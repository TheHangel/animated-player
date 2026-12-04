package dev.hangel.animatedplayer.compat;

/** 3x3 matrix, mRC = row R, column C. */
public final class Matrix3f {
    float m00 = 1.0F, m01, m02;
    float m10, m11 = 1.0F, m12;
    float m20, m21, m22 = 1.0F;

    public Matrix3f() {
    }

    public Matrix3f(Matrix3f o) {
        this.m00 = o.m00; this.m01 = o.m01; this.m02 = o.m02;
        this.m10 = o.m10; this.m11 = o.m11; this.m12 = o.m12;
        this.m20 = o.m20; this.m21 = o.m21; this.m22 = o.m22;
    }

    Matrix3f(Quaternion q) {
        float i = q.i, j = q.j, k = q.k, r = q.r;
        float ii = 2.0F * i * i, jj = 2.0F * j * j, kk = 2.0F * k * k;
        float ij = i * j, jk = j * k, ki = k * i, ir = i * r, jr = j * r, kr = k * r;
        this.m00 = 1.0F - jj - kk;
        this.m11 = 1.0F - kk - ii;
        this.m22 = 1.0F - ii - jj;
        this.m10 = 2.0F * (ij + kr);
        this.m01 = 2.0F * (ij - kr);
        this.m20 = 2.0F * (ki - jr);
        this.m02 = 2.0F * (ki + jr);
        this.m21 = 2.0F * (jk + ir);
        this.m12 = 2.0F * (jk - ir);
    }

    /** this = this * o */
    public void multiply(Matrix3f o) {
        float a00 = this.m00 * o.m00 + this.m01 * o.m10 + this.m02 * o.m20;
        float a01 = this.m00 * o.m01 + this.m01 * o.m11 + this.m02 * o.m21;
        float a02 = this.m00 * o.m02 + this.m01 * o.m12 + this.m02 * o.m22;
        float a10 = this.m10 * o.m00 + this.m11 * o.m10 + this.m12 * o.m20;
        float a11 = this.m10 * o.m01 + this.m11 * o.m11 + this.m12 * o.m21;
        float a12 = this.m10 * o.m02 + this.m11 * o.m12 + this.m12 * o.m22;
        float a20 = this.m20 * o.m00 + this.m21 * o.m10 + this.m22 * o.m20;
        float a21 = this.m20 * o.m01 + this.m21 * o.m11 + this.m22 * o.m21;
        float a22 = this.m20 * o.m02 + this.m21 * o.m12 + this.m22 * o.m22;
        this.m00 = a00; this.m01 = a01; this.m02 = a02;
        this.m10 = a10; this.m11 = a11; this.m12 = a12;
        this.m20 = a20; this.m21 = a21; this.m22 = a22;
    }

    void scale(float x, float y, float z) {
        this.m00 *= x; this.m10 *= x; this.m20 *= x;
        this.m01 *= y; this.m11 *= y; this.m21 *= y;
        this.m02 *= z; this.m12 *= z; this.m22 *= z;
    }
}
