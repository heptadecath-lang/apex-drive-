package com.apexdrive.render

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Column-major 4x4 matrices (OpenGL layout). */
object Mat4 {

    fun identity(out: FloatArray = FloatArray(16)): FloatArray {
        out.fill(0f)
        out[0] = 1f; out[5] = 1f; out[10] = 1f; out[15] = 1f
        return out
    }

    /** out = a * b */
    fun multiply(a: FloatArray, b: FloatArray, out: FloatArray = FloatArray(16)): FloatArray {
        val tmp = FloatArray(16)
        for (c in 0 until 4) for (r in 0 until 4) {
            var s = 0f
            for (k in 0 until 4) s += a[k * 4 + r] * b[c * 4 + k]
            tmp[c * 4 + r] = s
        }
        tmp.copyInto(out)
        return out
    }

    fun perspective(fovYDeg: Float, aspect: Float, near: Float, far: Float, out: FloatArray = FloatArray(16)): FloatArray {
        out.fill(0f)
        val f = (1.0 / tan(Math.toRadians(fovYDeg.toDouble()) / 2.0)).toFloat()
        out[0] = f / aspect
        out[5] = f
        out[10] = (far + near) / (near - far)
        out[11] = -1f
        out[14] = 2f * far * near / (near - far)
        return out
    }

    fun ortho(l: Float, r: Float, b: Float, t: Float, n: Float, f: Float, out: FloatArray = FloatArray(16)): FloatArray {
        out.fill(0f)
        out[0] = 2f / (r - l)
        out[5] = 2f / (t - b)
        out[10] = -2f / (f - n)
        out[12] = -(r + l) / (r - l)
        out[13] = -(t + b) / (t - b)
        out[14] = -(f + n) / (f - n)
        out[15] = 1f
        return out
    }

    fun lookAt(eye: FloatArray, center: FloatArray, up: FloatArray, out: FloatArray = FloatArray(16)): FloatArray {
        var fx = center[0] - eye[0]; var fy = center[1] - eye[1]; var fz = center[2] - eye[2]
        val fl = sqrt(fx * fx + fy * fy + fz * fz)
        fx /= fl; fy /= fl; fz /= fl
        var sx = fy * up[2] - fz * up[1]; var sy = fz * up[0] - fx * up[2]; var sz = fx * up[1] - fy * up[0]
        val sl = sqrt(sx * sx + sy * sy + sz * sz)
        sx /= sl; sy /= sl; sz /= sl
        val ux = sy * fz - sz * fy; val uy = sz * fx - sx * fz; val uz = sx * fy - sy * fx
        out.fill(0f)
        out[0] = sx; out[4] = sy; out[8] = sz
        out[1] = ux; out[5] = uy; out[9] = uz
        out[2] = -fx; out[6] = -fy; out[10] = -fz
        out[12] = -(sx * eye[0] + sy * eye[1] + sz * eye[2])
        out[13] = -(ux * eye[0] + uy * eye[1] + uz * eye[2])
        out[14] = fx * eye[0] + fy * eye[1] + fz * eye[2]
        out[15] = 1f
        return out
    }

    fun translation(x: Float, y: Float, z: Float, out: FloatArray = FloatArray(16)): FloatArray {
        identity(out); out[12] = x; out[13] = y; out[14] = z
        return out
    }

    fun rotationX(a: Float, out: FloatArray = FloatArray(16)): FloatArray {
        identity(out)
        val c = cos(a); val s = sin(a)
        out[5] = c; out[6] = s; out[9] = -s; out[10] = c
        return out
    }

    fun rotationY(a: Float, out: FloatArray = FloatArray(16)): FloatArray {
        identity(out)
        val c = cos(a); val s = sin(a)
        out[0] = c; out[2] = -s; out[8] = s; out[10] = c
        return out
    }

    fun rotationZ(a: Float, out: FloatArray = FloatArray(16)): FloatArray {
        identity(out)
        val c = cos(a); val s = sin(a)
        out[0] = c; out[1] = s; out[4] = -s; out[5] = c
        return out
    }

    fun transformPoint(m: FloatArray, p: FloatArray, out: FloatArray = FloatArray(3)): FloatArray {
        val x = p[0]; val y = p[1]; val z = p[2]
        out[0] = m[0] * x + m[4] * y + m[8] * z + m[12]
        out[1] = m[1] * x + m[5] * y + m[9] * z + m[13]
        out[2] = m[2] * x + m[6] * y + m[10] * z + m[14]
        return out
    }

    fun transformDir(m: FloatArray, d: FloatArray, out: FloatArray = FloatArray(3)): FloatArray {
        val x = d[0]; val y = d[1]; val z = d[2]
        out[0] = m[0] * x + m[4] * y + m[8] * z
        out[1] = m[1] * x + m[5] * y + m[9] * z
        out[2] = m[2] * x + m[6] * y + m[10] * z
        return out
    }
}
