package com.apexdrive.game

import android.content.Context
import com.apexdrive.render.Camera
import com.apexdrive.render.Drawable
import kotlin.math.cos
import kotlin.math.sin

/** Scene state. Owns no GL objects until createGpuResources() runs on the GL thread. */
class GameWorld(@Suppress("unused") private val context: Context) {
    val camera = Camera()
    val drawables = ArrayList<Drawable>()
    /** Centre of the shadow frustum, follows the car. */
    val shadowCenter = floatArrayOf(0f, 0f, -30f)
    val input = TouchInput()
    val vehicle = Vehicle()

    fun createGpuResources() {
        drawables.addAll(PlaceholderTrack.build())
    }

    fun update(dt: Float) {
        vehicle.update(dt, input)

        val cx = vehicle.x
        val cz = vehicle.z
        val fx = sin(vehicle.heading)
        val fz = -cos(vehicle.heading)

        // Temporary chase camera. Replaced by the in-cabin camera in the cabin step.
        camera.eye[0] = cx - fx * 7f
        camera.eye[1] = 3f
        camera.eye[2] = cz - fz * 7f
        camera.target[0] = cx + fx * 8f
        camera.target[1] = 1f
        camera.target[2] = cz + fz * 8f

        shadowCenter[0] = cx
        shadowCenter[1] = 0f
        shadowCenter[2] = cz
    }
}
