// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Elegir entre lo que encuentran el modelo y el método clásico, y dar a la
 * vista previa un contorno que no tiemble.
 */
package io.github.nivaca.pyscanner.imageprocessing

object PageDetector {

    /** Above this, the model's page is taken without asking the classic method. */
    const val TRUSTED = 0.85

    /**
     * The page to show: the model's if it is clear; otherwise the more
     * trusted of the two. [classic] is called only when needed, since it
     * costs time on every frame.
     */
    fun choose(model: Detection?, classic: () -> Detection?): Detection? {
        if (model != null && model.confidence >= TRUSTED) return model
        val other = classic()
        return listOfNotNull(model, other).maxByOrNull { it.confidence }
    }
}

/**
 * Smooths the outline from frame to frame. A page is shown only after it
 * has stayed in place for [steadyFrames] frames, and then follows the new
 * frames part of the way ([follow]), so that it does not shake; a jump
 * larger than [jump] (in pixels of the analysed image) starts again.
 *
 * The idea, and the numbers, come from FairScan's QuadStabilizer
 * (GPL-3.0-or-later), which was read; this one is written anew and adds
 * the smoothing.
 */
class Stabilizer(
    private val steadyFrames: Int = 3,
    private val jump: Double = 20.0,
    private val follow: Double = 0.5,
) {
    private var shown: Quad? = null
    private var last: Quad? = null
    private var steady = 0

    /** The outline to draw after a new frame, or null for none. */
    fun update(found: Quad?): Quad? {
        val previous = last
        last = found
        // Nothing found: the outline goes at once
        if (found == null) {
            steady = 0; shown = null
            return null
        }
        steady = if (previous != null && distance(previous, found) < jump) steady + 1 else 1
        if (steady < steadyFrames) {
            shown = null
            return null
        }
        // Acercarse al nuevo contorno sin saltar a él
        val current = shown
        shown = if (current == null) found else blend(current, found, follow)
        return shown
    }

    companion object {
        /** The largest move of any corner between two quads. */
        fun distance(a: Quad, b: Quad): Double =
            a.corners.zip(b.corners).maxOf { (p, q) -> p.distanceTo(q) }

        fun blend(a: Quad, b: Quad, t: Double): Quad {
            val c = a.corners.zip(b.corners).map { (p, q) -> Point(p.x + t * (q.x - p.x), p.y + t * (q.y - p.y)) }
            return Quad(c[0], c[1], c[2], c[3])
        }
    }
}
