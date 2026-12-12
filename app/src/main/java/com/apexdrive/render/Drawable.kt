package com.apexdrive.render

/** One draw call: mesh, world transform, base colour and optional albedo texture (0 = none). */
class Drawable(
    val mesh: Mesh,
    val model: FloatArray,
    val albedo: FloatArray,
    val reflect: Float = 0f,
    val albedoTex: Int = 0
)
