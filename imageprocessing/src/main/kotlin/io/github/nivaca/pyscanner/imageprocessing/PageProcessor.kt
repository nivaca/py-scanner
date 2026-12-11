// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * De la foto a la página terminada: enderezada con sus proporciones reales,
 * limpia según su modo y girada como se pidió.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.opencv.core.Core
import org.opencv.core.Mat
import kotlin.math.roundToInt

object PageProcessor {

    /** The longest side of a finished page: an A4 at 300 dots per inch. */
    const val MAX_SIDE = 3508

    /**
     * The finished page from [photo] (BGR, 8 bits): the part inside [quad]
     * straightened ([focal] as in [Proportions]), cleaned with [filter],
     * and turned clockwise by [rotation] degrees (0, 90, 180 or 270).
     */
    fun process(photo: Mat, quad: Quad, focal: Double?, filter: Filter, rotation: Int, maxSide: Int = MAX_SIDE): Mat {
        var size = Proportions.size(quad, photo.width(), photo.height(), focal)
        // Más píxeles que los de la foto no añaden detalle
        val longest = maxOf(size.width, size.height)
        if (longest > maxSide) {
            val s = maxSide.toDouble() / longest
            size = Size((size.width * s).roundToInt(), (size.height * s).roundToInt())
        }
        val straight = Perspective.straighten(photo, quad, size)
        val clean = Enhance.apply(straight, filter)
        straight.release()
        rotate(clean, rotation)
        return clean
    }

    /**
     * How much a JPEG whose longest side is [longSide] can be reduced while
     * it is decoded (libjpeg does 1/2, 1/4 and 1/8 almost for free) and
     * still keep [atLeast] pixels on that side: 8, 4, 2 or 1.
     */
    fun reduction(longSide: Int, atLeast: Int = 960): Int =
        listOf(8, 4, 2).firstOrNull { longSide / it >= atLeast } ?: 1

    /** Turns [mat] clockwise by [degrees], in place. */
    fun rotate(mat: Mat, degrees: Int) {
        when (((degrees % 360) + 360) % 360) {
            90 -> Core.rotate(mat, mat, Core.ROTATE_90_CLOCKWISE)
            180 -> Core.rotate(mat, mat, Core.ROTATE_180)
            270 -> Core.rotate(mat, mat, Core.ROTATE_90_COUNTERCLOCKWISE)
        }
    }
}
