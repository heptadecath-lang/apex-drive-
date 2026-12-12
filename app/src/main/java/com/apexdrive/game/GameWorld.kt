package com.apexdrive.game

import android.content.Context
import com.apexdrive.render.Camera
import com.apexdrive.render.Drawable

/** Holds scene state. Owns no GL objects until createGpuResources() runs on the GL thread. */
class GameWorld(@Suppress("unused") private val context: Context) {
    val camera = Camera()
    val drawables = ArrayList<Drawable>()
    /** Centre of the shadow frustum (follows the car in later steps). */
    val shadowCenter = floatArrayOf(0f, 0f, -30f)

    fun createGpuResources() {
        drawables.addAll(PlaceholderTrack.build())
    }

    fun update(dt: Float) {
        // Vehicle and input are added in the physics step.
    }
}
