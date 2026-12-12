package com.apexdrive.game

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan

/**
 * Arcade-sim bicycle model with a lateral slip state.
 * Body frame: forward and right. Heading 0 = facing -Z; heading grows when turning right.
 * Units: metres, seconds, radians.
 */
class Vehicle {
    var x = 0f
    var z = 0f
    var heading = 0f
    var vx = 0f             // forward speed, m/s, >= 0
    var vy = 0f             // lateral speed, m/s, + = right
    var steerAngle = 0f     // rad, + = right
    var accelLong = 0f      // m/s^2, + forward (drives nose pitch)
    var accelLat = 0f       // m/s^2, + right (drives body roll)

    val speedKmh: Float get() = vx * 3.6f

    fun update(dt: Float, input: TouchInput) {
        val throttle = input.throttle
        val brake = input.brake

        // Steering: target angle depends on speed, the wheel moves with a rate limit.
        val targetSteer = input.steer * maxSteerFor(vx)
        val rate = STEER_RATE * dt
        steerAngle += (targetSteer - steerAngle).coerceIn(-rate, rate)

        // Longitudinal: engine tapers toward top speed, brakes, drag, rolling resistance.
        var a = 0f
        if (throttle > 0f) a += ENGINE_ACCEL * throttle * max(0f, 1f - vx / MAX_SPEED)
        if (brake > 0f) a -= BRAKE_DECEL * brake
        a -= DRAG * vx * vx
        if (vx > 0.01f) a -= ROLLING
        vx = max(0f, vx + a * dt)

        // Lateral: yaw from the bicycle model, sideways velocity with grip that drops past the limit.
        val yawRate = vx * tan(steerAngle) / WHEELBASE
        val lat = vx * yawRate              // centripetal demand, + right
        val k = if (abs(lat) < GRIP_LIMIT) GRIP_HIGH else GRIP_LOW
        vy += (-lat - k * vy) * dt
        heading += yawRate * dt

        // World position from body velocity.
        val fx = sin(heading)
        val fz = -cos(heading)
        val rx = cos(heading)
        val rz = sin(heading)
        x += (fx * vx + rx * vy) * dt
        z += (fz * vx + rz * vy) * dt

        accelLong = a
        accelLat = lat
    }

    companion object {
        const val WHEELBASE = 2.7f
        const val STEER_RATE = 4.0f
        const val ENGINE_ACCEL = 5.5f
        const val BRAKE_DECEL = 11f
        const val ROLLING = 0.15f
        const val DRAG = 0.0004f
        const val MAX_SPEED = 42f           // about 150 km/h
        const val GRIP_LIMIT = 8.5f         // m/s^2 lateral before the car starts sliding
        const val GRIP_HIGH = 7f
        const val GRIP_LOW = 1.6f

        /** Max steer angle shrinks above 10 m/s so lateral acceleration stays near the grip limit. */
        fun maxSteerFor(v: Float): Float {
            val scale = if (v <= 10f) 1f else (10f / max(v, 10f)).toDouble().pow(1.5).toFloat()
            return min(0.2f, 0.2f * scale)
        }
    }
}
