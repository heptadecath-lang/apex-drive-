package com.apexdrive.game

import android.content.Context
import com.apexdrive.render.Camera
import com.apexdrive.render.Drawable

/** Scene state. Owns no GL objects until createGpuResources() runs on the GL thread. */
class GameWorld(@Suppress("unused") private val context: Context) {
    val camera = Camera()
    val drawables = ArrayList<Drawable>()
    /** Centre of the shadow frustum, follows the car. */
    val shadowCenter = floatArrayOf(0f, 0f, -30f)
    val input = TouchInput()
    val vehicle = Vehicle()
    private lateinit var rig: CarRig

    fun createGpuResources() {
        drawables.addAll(PlaceholderTrack.build())
        rig = CabinPlaceholder.createRig()
        drawables.addAll(rig.parts.map { it.drawable })
    }

    fun update(dt: Float) {
        vehicle.update(dt, input)
        rig.update(dt, vehicle)
        rig.placeCamera(camera)

        shadowCenter[0] = vehicle.x
        shadowCenter[1] = 0f
        shadowCenter[2] = vehicle.z
    }
}
