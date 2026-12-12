package com.apexdrive.game

import com.apexdrive.assets.GlbModel
import com.apexdrive.render.Camera
import com.apexdrive.render.Drawable
import com.apexdrive.render.Mat4
import kotlin.math.exp

/** A car-local part: its drawable is rebuilt each frame as chassis * local. */
class CarPart(val drawable: Drawable, val local: FloatArray)

/**
 * Chassis transform plus body motion.
 * Roll follows lateral acceleration (body leans outward in turns).
 * Pitch follows longitudinal acceleration (nose lifts under throttle, dips under braking).
 * The in-cabin camera is attached to the chassis, so it inherits roll and nod.
 * Wheel parts spin about the wheel node's local Z (its hub is the node origin).
 */
class CarRig(
    private val parts: List<CarPart>,
    private val wheels: List<CarPart>,
    private val wheelBase: FloatArray
) {
    val drawables: List<Drawable> = (parts + wheels).map { it.drawable }
    private val all = parts + wheels

    private var roll = 0f
    private var pitch = 0f
    private val chassis = FloatArray(16)
    private val tT = FloatArray(16)
    private val tRy = FloatArray(16)
    private val tRx = FloatArray(16)
    private val tRz = FloatArray(16)
    private val tA = FloatArray(16)
    private val tB = FloatArray(16)
    private val spin = FloatArray(16)
    private val wheelLocal = FloatArray(16)

    fun update(dt: Float, v: Vehicle) {
        val k = 1f - exp(-dt * 8f)
        val targetRoll = (v.accelLat * ROLL_PER_ACCEL).coerceIn(-MAX_ROLL, MAX_ROLL)
        val targetPitch = (v.accelLong * PITCH_PER_ACCEL).coerceIn(-MAX_PITCH, MAX_PITCH)
        roll += (targetRoll - roll) * k
        pitch += (targetPitch - pitch) * k

        // chassis = T(pos) * Ry(-heading) * Rx(pitch) * Rz(roll)
        Mat4.translation(v.x, 0f, v.z, tT)
        Mat4.rotationY(-v.heading, tRy)
        Mat4.rotationX(pitch, tRx)
        Mat4.rotationZ(roll, tRz)
        Mat4.multiply(tRx, tRz, tA)
        Mat4.multiply(tRy, tA, tB)
        Mat4.multiply(tT, tB, chassis)

        // Steering wheel spins with steering input. Positive steer (right) turns the wheel clockwise.
        Mat4.rotationZ(-v.steerAngle * STEER_RATIO, spin)
        Mat4.multiply(wheelBase, spin, wheelLocal)
        for (w in wheels) wheelLocal.copyInto(w.local)

        for (p in all) Mat4.multiply(chassis, p.local, p.drawable.model)
    }

    fun placeCamera(cam: Camera) {
        Mat4.transformPoint(chassis, EYE_LOCAL, cam.eye)
        Mat4.transformPoint(chassis, LOOK_LOCAL, cam.target)
        Mat4.transformDir(chassis, UP_LOCAL, cam.up)
    }

    companion object {
        const val ROLL_PER_ACCEL = 0.0045f
        const val MAX_ROLL = 0.07f
        const val PITCH_PER_ACCEL = 0.0035f
        const val MAX_PITCH = 0.04f
        const val STEER_RATIO = 14f
        /** Node name in car.glb whose primitives form the spinning steering wheel. */
        const val WHEEL_NODE = "steering_wheel"
        val EYE_LOCAL = floatArrayOf(0f, 1.15f, -0.2f)
        val LOOK_LOCAL = floatArrayOf(0f, 1.05f, -40f)
        val UP_LOCAL = floatArrayOf(0f, 1f, 0f)

        /** Builds the rig from car.glb. Car-local frame: -Z forward, +Y up, metres. */
        fun fromGlb(model: GlbModel): CarRig {
            val parts = ArrayList<CarPart>()
            val wheels = ArrayList<CarPart>()
            var wheelBase: FloatArray? = null
            for (p in model.primitives) {
                val d = Drawable(p.mesh, Mat4.identity(), p.albedo, 0.35f, p.albedoTex)
                if (p.nodeName == WHEEL_NODE) {
                    if (wheelBase == null) wheelBase = p.world.copyOf()
                    wheels.add(CarPart(d, Mat4.identity()))
                } else {
                    parts.add(CarPart(d, p.world.copyOf()))
                }
            }
            return CarRig(parts, wheels, wheelBase ?: Mat4.identity())
        }
    }
}
