package com.apexdrive

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.apexdrive.game.GameWorld
import com.apexdrive.render.GlRenderer
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var world: GameWorld
    private lateinit var glView: GLSurfaceView
    private lateinit var speedText: TextView
    private val uiHandler = Handler(Looper.getMainLooper())

    /** Refreshes the speedometer 10 times a second, off the GL thread. */
    private val hudTick = object : Runnable {
        override fun run() {
            speedText.text = "${world.vehicle.speedKmh.roundToInt()} км/ч"
            uiHandler.postDelayed(this, 100L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        world = GameWorld(this)
        glView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(3)
            setEGLConfigChooser(8, 8, 8, 8, 24, 0)
            preserveEGLContextOnPause = true
            setRenderer(GlRenderer(world))
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }

        // Transparent overlay above the GL surface captures all touches for the controls.
        val overlay = View(this).apply {
            setOnTouchListener { v, e ->
                world.input.onTouch(e, v.width, v.height)
                true
            }
        }

        speedText = TextView(this).apply {
            textSize = 28f
            setTextColor(0xFFFFFFFF.toInt())
            setShadowLayer(6f, 0f, 0f, 0xFF000000.toInt())
            gravity = Gravity.CENTER
            text = "0 км/ч"
        }

        val root = FrameLayout(this)
        val match = FrameLayout.LayoutParams.MATCH_PARENT
        root.addView(glView, FrameLayout.LayoutParams(match, match))
        root.addView(overlay, FrameLayout.LayoutParams(match, match))
        root.addView(
            speedText,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = 24 }
        )
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        glView.onResume()
        uiHandler.post(hudTick)
    }

    override fun onPause() {
        super.onPause()
        uiHandler.removeCallbacks(hudTick)
        glView.onPause()
    }
}
