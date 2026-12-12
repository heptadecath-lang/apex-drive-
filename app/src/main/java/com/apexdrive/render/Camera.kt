package com.apexdrive.render

/** Perspective camera. Callers mutate eye/target/up each frame; call updateMatrices after. */
class Camera {
    val eye = floatArrayOf(0f, 1.2f, 4f)
    val target = floatArrayOf(0f, 1.0f, -20f)
    val up = floatArrayOf(0f, 1f, 0f)
    var fovDeg = 70f

    val view = FloatArray(16)
    val proj = FloatArray(16)
    val viewProj = FloatArray(16)
    val forward = FloatArray(3)
    val right = FloatArray(3)
    val camUp = FloatArray(3)

    fun updateMatrices(aspect: Float) {
        Mat4.lookAt(eye, target, up, view)
        Mat4.perspective(fovDeg, aspect, 0.3f, 2500f, proj)
        Mat4.multiply(proj, view, viewProj)
        Vec3.normalize(Vec3.sub(target, eye), forward)
        Vec3.normalize(Vec3.cross(forward, up), right)
        Vec3.cross(right, forward, camUp)
    }
}
