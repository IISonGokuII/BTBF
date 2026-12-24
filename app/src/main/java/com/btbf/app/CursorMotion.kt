package com.btbf.app

import kotlin.math.min

/**
 * Bewegung des Mauszeigers ohne Android-Abhängigkeit: Position, Beschleunigung, Randscrollen.
 * Alle Längen in Pixeln, Zeiten in Sekunden.
 */
class CursorMotion(private val density: Float) {

    var x = 0f; private set
    var y = 0f; private set
    var speedFactor = 1f

    private var width = 0f
    private var height = 0f
    private var dirX = 0
    private var dirY = 0
    private var held = 0f

    val isMoving get() = dirX != 0 || dirY != 0

    /** Neue Fläche; der Zeiger startet in der Mitte und bleibt danach relativ an seinem Platz. */
    fun resize(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        x = if (width > 0f) x / width * w else w / 2
        y = if (height > 0f) y / height * h else h / 2
        width = w
        height = h
    }

    /** Taste gedrückt: sofort ein kleiner Schritt, damit auch kurzes Antippen wirkt. */
    fun press(dx: Int, dy: Int) {
        if (dx != 0) dirX = dx
        if (dy != 0) dirY = dy
        held = 0f
        move(dx * TAP_DP * density, dy * TAP_DP * density)
    }

    fun release(dx: Int, dy: Int) {
        if (dx != 0 && dirX == dx) dirX = 0
        if (dy != 0 && dirY == dy) dirY = 0
    }

    fun stop() {
        dirX = 0
        dirY = 0
    }

    /** Ein Bild weiter. Liefert, wie weit die Seite scrollen soll (x, y), weil der Zeiger am Rand steht. */
    fun advance(dt: Float): Pair<Float, Float> {
        if (!isMoving) return 0f to 0f
        held += dt
        val ramp = min(1f, held / RAMP_SECONDS)
        val distance = (MIN_DP + (MAX_DP - MIN_DP) * ramp) * density * speedFactor * dt
        return move(dirX * distance, dirY * distance)
    }

    private fun move(dx: Float, dy: Float): Pair<Float, Float> {
        val newX = (x + dx).coerceIn(0f, maxOf(0f, width - 1))
        val newY = (y + dy).coerceIn(0f, maxOf(0f, height - 1))
        val rest = (x + dx - newX) to (y + dy - newY)
        x = newX
        y = newY
        return rest
    }

    private companion object {
        const val TAP_DP = 8f
        const val MIN_DP = 160f
        const val MAX_DP = 900f
        const val RAMP_SECONDS = 0.9f
    }
}
