package com.apexdrive.game

import com.apexdrive.render.Drawable
import com.apexdrive.render.Mat4
import com.apexdrive.render.MeshBuilder

/** Flat ground and a straight road, used until track.glb arrives. */
object PlaceholderTrack {
    fun build(): List<Drawable> {
        val up = floatArrayOf(0f, 1f, 0f)
        val ground = MeshBuilder()
        ground.quad(
            floatArrayOf(-2000f, 0f, 2000f), floatArrayOf(2000f, 0f, 2000f),
            floatArrayOf(2000f, 0f, -2000f), floatArrayOf(-2000f, 0f, -2000f), up
        )
        val road = MeshBuilder()
        road.quad(
            floatArrayOf(-4.5f, 0.01f, 300f), floatArrayOf(4.5f, 0.01f, 300f),
            floatArrayOf(4.5f, 0.01f, -2000f), floatArrayOf(-4.5f, 0.01f, -2000f), up
        )
        return listOf(
            Drawable(ground.build(), Mat4.identity(), floatArrayOf(0.24f, 0.36f, 0.18f)),
            Drawable(road.build(), Mat4.identity(), floatArrayOf(0.12f, 0.12f, 0.13f))
        )
    }
}
