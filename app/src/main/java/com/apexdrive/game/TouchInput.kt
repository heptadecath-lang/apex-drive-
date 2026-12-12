package com.apexdrive.game

import android.view.MotionEvent

/**
 * Touch layout (landscape):
 *  - left half: steering. Horizontal position maps to -1 (left edge) ... +1 (centre line).
 *  - right half: brake (strip just right of centre) and gas (right quarter).
 * Multi-touch is supported: each pointer is classified on every event.
 */
class TouchInput {
    @Volatile var steer = 0f
    @Volatile var throttle = 0f
    @Volatile var brake = 0f

    fun onTouch(ev: MotionEvent, viewW: Int, viewH: Int) {
        val w = if (viewW > 0) viewW.toFloat() else 1f
        val cancel = ev.actionMasked == MotionEvent.ACTION_CANCEL
        val lifted = when (ev.actionMasked) {
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> ev.actionIndex
            else -> -1
        }
        var s = 0f
        var gas = false
        var brk = false
        if (!cancel) {
            for (i in 0 until ev.pointerCount) {
                if (i == lifted) continue
                val x = ev.getX(i) / w
                when {
                    x < 0.5f -> s = ((x - 0.25f) / 0.25f).coerceIn(-1f, 1f)
                    x >= 0.75f -> gas = true
                    else -> brk = true
                }
            }
        }
        steer = s
        throttle = if (gas) 1f else 0f
        brake = if (brk) 1f else 0f
    }
}
