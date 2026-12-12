package com.apexdrive.game

import android.content.Context
import android.util.Log
import com.apexdrive.assets.GlbLoader
import com.apexdrive.assets.GlbModel
import com.apexdrive.render.Camera
import com.apexdrive.render.Drawable
import kotlin.math.cos
import kotlin.math.sin

/**
 * Scene state. Owns no GL objects until createGpuResources() runs on the GL thread.
 * Assets (APK assets/, loaded via GlbLoader):
 *   models/track/track.glb  - road and ground, metres, road along -Z
 *   models/car/car.glb      - car with cabin; node "steering_wheel" is the spinning wheel
 * If a file is missing or fails to parse, the placeholder geometry is used instead.
 */
class GameWorld(private val context: Context) {
    companion object {
        private const val TAG = "ApexDrive"
    }

    val camera = Camera()
    val drawables = ArrayList<Drawable>()
    /** Centre of the shadow frustum, follows the car. */
    val shadowCenter = floatArrayOf(0f, 0f, -30f)
    val input = TouchInput()
    val vehicle = Vehicle()
    private lateinit var rig: CarRig

    fun createGpuResources() {
        val track = safeLoad("models/track/track.glb")
        if (track != null) {
            for (p in track.primitives) {
                drawables.add(Drawable(p.mesh, p.world.copyOf(), p.albedo, 0f, p.albedoTex))
            }
        } else {
            drawables.addAll(PlaceholderTrack.build())
        }

        val car = safeLoad("models/car/car.glb")
        rig = if (car != null) CarRig.fromGlb(car) else CabinPlaceholder.createRig()
        drawables.addAll(rig.drawables)

        Log.i(TAG, "assets: track=${track != null}, car=${car != null}")
    }

    private fun safeLoad(path: String): GlbModel? = try {
        GlbLoader.load(context, path)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to load $path, using placeholder", e)
        null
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
