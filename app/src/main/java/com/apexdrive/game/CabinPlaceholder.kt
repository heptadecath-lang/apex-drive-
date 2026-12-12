package com.apexdrive.game

import com.apexdrive.render.Drawable
import com.apexdrive.render.Mat4
import com.apexdrive.render.MeshBuilder

/** Box-shaped cabin and a torus steering wheel, used until car.glb arrives. Car-local frame: -Z forward, +Y up, +X right. */
object CabinPlaceholder {

    fun createRig(): CarRig {
        val interior = MeshBuilder()
        interior.box(0f, 0.85f, -0.75f, 1.7f, 0.25f, 0.8f)     // dashboard
        interior.box(0f, 0.65f, -0.45f, 0.3f, 0.3f, 0.6f)      // centre console
        interior.box(-0.9f, 1.0f, -0.9f, 0.1f, 1.3f, 0.1f)     // left A-pillar
        interior.box(0.9f, 1.0f, -0.9f, 0.1f, 1.3f, 0.1f)      // right A-pillar
        interior.box(0f, 1.65f, -0.6f, 1.9f, 0.1f, 2.4f)       // roof
        val cabin = CarPart(
            Drawable(interior.build(), Mat4.identity(), floatArrayOf(0.08f, 0.08f, 0.09f)),
            Mat4.identity()
        )

        // Wheel lies in its own XY plane. Spokes are part of the same mesh so they spin with it.
        val wheelMb = MeshBuilder()
        wheelMb.torus(0f, 0f, 0f, 0.18f, 0.018f, 32, 12)
        wheelMb.box(0f, 0f, 0f, 0.34f, 0.025f, 0.02f)
        wheelMb.box(0f, 0f, 0f, 0.025f, 0.34f, 0.02f)
        val wheel = CarPart(
            Drawable(wheelMb.build(), Mat4.identity(), floatArrayOf(0.05f, 0.05f, 0.05f)),
            Mat4.identity()
        )

        // Wheel sits left of centre (left-hand drive), tilted toward the driver.
        val wheelBase = Mat4.multiply(
            Mat4.translation(-0.35f, 0.95f, -0.35f),
            Mat4.rotationX(-0.45f)
        )
        return CarRig(listOf(cabin, wheel), wheelBase, wheel)
    }
}
