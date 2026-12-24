package com.btbf.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View

/**
 * Durchsichtige Ebene über der Seite, die den runden Zeiger zeichnet und bewegt.
 * Versteckt wird sie mit INVISIBLE statt GONE, damit ihre Größe immer bekannt ist.
 */
class CursorView(context: Context, attrs: AttributeSet?) : View(context, attrs), Choreographer.FrameCallback {

    private val density = resources.displayMetrics.density
    val motion = CursorMotion(density)

    /** Wird gerufen, wenn der Zeiger am Rand weitergedrückt wird. */
    var onEdgeScroll: (dx: Float, dy: Float) -> Unit = { _, _ -> }

    private var lastFrame = 0L
    private val hide = Runnable { visibility = INVISIBLE }

    private val shadow = stroke(Color.argb(150, 0, 0, 0), 7f)
    private val ring = stroke(Color.WHITE, 4f)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(110, 229, 9, 20) }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(229, 9, 20) }

    private fun stroke(c: Int, widthDp: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = c
        strokeWidth = widthDp * density
    }

    fun press(dx: Int, dy: Int) {
        val wasMoving = motion.isMoving
        motion.press(dx, dy)
        show()
        if (!wasMoving) {
            lastFrame = 0L
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun release(dx: Int, dy: Int) = motion.release(dx, dy)

    fun stop() {
        motion.stop()
        Choreographer.getInstance().removeFrameCallback(this)
    }

    /** Zeiger einblenden; nach einigen Sekunden ohne Eingabe verschwindet er wieder. */
    fun show() {
        visibility = VISIBLE
        invalidate()
        removeCallbacks(hide)
        postDelayed(hide, HIDE_AFTER_MS)
    }

    fun hideNow() {
        stop()
        removeCallbacks(hide)
        visibility = INVISIBLE
    }

    override fun doFrame(now: Long) {
        if (!motion.isMoving) return
        val dt = if (lastFrame == 0L) 0f else ((now - lastFrame) / 1e9f).coerceAtMost(0.05f)
        lastFrame = now
        val (sx, sy) = motion.advance(dt)
        if (sx != 0f || sy != 0f) onEdgeScroll(sx, sy)
        show()
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = motion.resize(w.toFloat(), h.toFloat())

    override fun onDetachedFromWindow() {
        hideNow()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val r = RADIUS_DP * density
        canvas.drawCircle(motion.x, motion.y, r, shadow)
        canvas.drawCircle(motion.x, motion.y, r, fill)
        canvas.drawCircle(motion.x, motion.y, r, ring)
        canvas.drawCircle(motion.x, motion.y, 3f * density, dot)
    }

    /** Berührungen gehen immer an die Seite darunter. */
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent) = false

    private companion object {
        const val RADIUS_DP = 16f
        const val HIDE_AFTER_MS = 5000L
    }
}
