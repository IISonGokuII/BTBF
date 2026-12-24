package com.btbf.app

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.core.view.ViewConfigurationCompat

/**
 * Übersetzt den Zeiger in echte Android-Eingaben. Anders als `element.click()` per JavaScript
 * erreicht das auch eingebettete Player (iframes) und zählt für die Seite als Nutzereingabe.
 */
object PointerInput {

    fun click(target: View, x: Float, y: Float) {
        val down = touch(target, MotionEvent.ACTION_DOWN, x, y, SystemClock.uptimeMillis())
        target.postDelayed({ touch(target, MotionEvent.ACTION_UP, x, y, down) }, 60)
    }

    /** Berührt die Stelle, ohne zu klicken, damit WebView.hitTestResult das Element dort liefert. */
    fun probe(target: View, x: Float, y: Float, then: () -> Unit) {
        val down = touch(target, MotionEvent.ACTION_DOWN, x, y, SystemClock.uptimeMillis())
        target.postDelayed({
            touch(target, MotionEvent.ACTION_CANCEL, x, y, down)
            then()
        }, 200)
    }

    /** Scrollt das Element unter dem Zeiger, auch scrollbare Bereiche innerhalb der Seite. */
    fun scroll(target: View, x: Float, y: Float, dx: Float, dy: Float) {
        val config = android.view.ViewConfiguration.get(target.context)
        val fx = ViewConfigurationCompat.getScaledHorizontalScrollFactor(config, target.context)
        val fy = ViewConfigurationCompat.getScaledVerticalScrollFactor(config, target.context)
        val coords = coords(x, y).apply {
            setAxisValue(MotionEvent.AXIS_HSCROLL, dx / fx)
            setAxisValue(MotionEvent.AXIS_VSCROLL, -dy / fy)
        }
        val now = SystemClock.uptimeMillis()
        send(now, now, MotionEvent.ACTION_SCROLL, coords, InputDevice.SOURCE_MOUSE, MotionEvent.TOOL_TYPE_MOUSE) {
            target.dispatchGenericMotionEvent(it)
        }
    }

    private fun touch(target: View, action: Int, x: Float, y: Float, downTime: Long): Long {
        send(
            downTime, SystemClock.uptimeMillis(), action, coords(x, y),
            InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.TOOL_TYPE_FINGER
        ) { target.dispatchTouchEvent(it) }
        return downTime
    }

    private fun coords(px: Float, py: Float) = MotionEvent.PointerCoords().apply {
        x = px
        y = py
        pressure = 1f
        size = 1f
    }

    private fun send(
        downTime: Long, time: Long, action: Int, coords: MotionEvent.PointerCoords,
        source: Int, tool: Int, dispatch: (MotionEvent) -> Unit
    ) {
        val props = MotionEvent.PointerProperties().apply { id = 0; toolType = tool }
        val event = MotionEvent.obtain(
            downTime, time, action, 1, arrayOf(props), arrayOf(coords), 0, 0, 1f, 1f, 0, 0, source, 0
        )
        dispatch(event)
        event.recycle()
    }
}
