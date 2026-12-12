package com.apexdrive.render

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** CPU-side geometry builder for placeholder meshes. */
class MeshBuilder {
    private val verts = ArrayList<Float>()
    private val idx = ArrayList<Int>()

    private fun vtx(p: FloatArray, n: FloatArray, u: Float, v: Float) {
        verts.add(p[0]); verts.add(p[1]); verts.add(p[2])
        verts.add(n[0]); verts.add(n[1]); verts.add(n[2])
        verts.add(u); verts.add(v)
    }

    /** Quad a,b,c,d. Winding doesn't matter: culling is disabled. */
    fun quad(a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray, n: FloatArray) {
        val base = verts.size / 8
        vtx(a, n, 0f, 0f); vtx(b, n, 1f, 0f); vtx(c, n, 1f, 1f); vtx(d, n, 0f, 1f)
        idx.add(base); idx.add(base + 1); idx.add(base + 2)
        idx.add(base); idx.add(base + 2); idx.add(base + 3)
    }

    fun box(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float) {
        val hx = sx / 2f; val hy = sy / 2f; val hz = sz / 2f
        fun p(x: Float, y: Float, z: Float) = floatArrayOf(cx + x, cy + y, cz + z)
        quad(p(hx, -hy, -hz), p(hx, hy, -hz), p(hx, hy, hz), p(hx, -hy, hz), floatArrayOf(1f, 0f, 0f))
        quad(p(-hx, -hy, hz), p(-hx, hy, hz), p(-hx, hy, -hz), p(-hx, -hy, -hz), floatArrayOf(-1f, 0f, 0f))
        quad(p(-hx, hy, -hz), p(-hx, hy, hz), p(hx, hy, hz), p(hx, hy, -hz), floatArrayOf(0f, 1f, 0f))
        quad(p(-hx, -hy, hz), p(-hx, -hy, -hz), p(hx, -hy, -hz), p(hx, -hy, hz), floatArrayOf(0f, -1f, 0f))
        quad(p(-hx, -hy, hz), p(hx, -hy, hz), p(hx, hy, hz), p(-hx, hy, hz), floatArrayOf(0f, 0f, 1f))
        quad(p(hx, -hy, -hz), p(-hx, -hy, -hz), p(-hx, hy, -hz), p(hx, hy, -hz), floatArrayOf(0f, 0f, -1f))
    }

    /** Torus lying in the XY plane (axis along Z), centred at cx,cy,cz. */
    fun torus(cx: Float, cy: Float, cz: Float, major: Float, minor: Float, seg: Int, side: Int) {
        val base = verts.size / 8
        for (i in 0..seg) for (j in 0..side) {
            val u = (2.0 * PI * i / seg).toFloat()
            val v = (2.0 * PI * j / side).toFloat()
            val cu = cos(u); val su = sin(u); val cv = cos(v); val sv = sin(v)
            val pos = floatArrayOf(
                cx + (major + minor * cv) * cu,
                cy + (major + minor * cv) * su,
                cz + minor * sv
            )
            val nrm = floatArrayOf(cv * cu, cv * su, sv)
            vtx(pos, nrm, i.toFloat() / seg, j.toFloat() / side)
        }
        for (i in 0 until seg) for (j in 0 until side) {
            val a = base + i * (side + 1) + j
            val b = a + side + 1
            idx.add(a); idx.add(b); idx.add(a + 1)
            idx.add(a + 1); idx.add(b); idx.add(b + 1)
        }
    }

    fun build(): Mesh = Mesh(verts.toFloatArray(), idx.toIntArray())
}
