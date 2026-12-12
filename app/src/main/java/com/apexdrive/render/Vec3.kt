package com.apexdrive.render

import kotlin.math.sqrt

/** Minimal 3-component vector helpers on FloatArray(3). */
object Vec3 {
    fun of(x: Float, y: Float, z: Float) = floatArrayOf(x, y, z)

    fun dot(a: FloatArray, b: FloatArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]

    fun cross(a: FloatArray, b: FloatArray, out: FloatArray = FloatArray(3)): FloatArray {
        val x = a[1] * b[2] - a[2] * b[1]
        val y = a[2] * b[0] - a[0] * b[2]
        val z = a[0] * b[1] - a[1] * b[0]
        out[0] = x; out[1] = y; out[2] = z
        return out
    }

    fun normalize(a: FloatArray, out: FloatArray = FloatArray(3)): FloatArray {
        val l = sqrt(dot(a, a))
        val inv = if (l > 1e-8f) 1f / l else 0f
        out[0] = a[0] * inv; out[1] = a[1] * inv; out[2] = a[2] * inv
        return out
    }

    fun sub(a: FloatArray, b: FloatArray, out: FloatArray = FloatArray(3)): FloatArray {
        out[0] = a[0] - b[0]; out[1] = a[1] - b[1]; out[2] = a[2] - b[2]
        return out
    }
}
