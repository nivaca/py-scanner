// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La foto automática: cuando el contorno de una página se queda quieto un
 * rato, se dispara una vez; para otra foto, la página tiene que irse (o
 * taparse, al pasar la hoja) y volver.
 *
 * La foto sola con la página quieta es idea de OSS Document Scanner
 * (Martin Guillon, MIT), cuyo código solo se leyó; esperar a que la
 * página se vaya es regla propia.
 */
package io.github.nivaca.pyscanner.imageprocessing

class AutoShutter(
    /** How long the page must stay still, in milliseconds. */
    private val hold: Long = 1200,
    /** The least confidence in the outline for it to count. */
    private val minConfidence: Double = 0.8,
    /** Frames without a page that make the shutter ready again. */
    private val goneFrames: Int = 3,
) {
    private var since: Long? = null
    private var ready = true
    private var gone = 0

    /** The progress (0 to 1) towards a photo, and whether to take it now. */
    data class State(val progress: Float, val shoot: Boolean)

    /** After a frame: [shown] is the steady outline (or null), at time [now] in ms. */
    fun update(shown: Quad?, confidence: Double, now: Long): State {
        if (shown == null) {
            since = null
            // La página se fue: la próxima que llegue será otra
            if (++gone >= goneFrames) ready = true
            return State(0f, false)
        }
        gone = 0
        if (!ready || confidence < minConfidence) {
            since = null
            return State(0f, false)
        }
        val start = since ?: now.also { since = it }
        val progress = ((now - start).toFloat() / hold).coerceIn(0f, 1f)
        if (progress < 1f) return State(progress, false)
        // Una sola foto por página
        ready = false
        since = null
        return State(1f, true)
    }
}
