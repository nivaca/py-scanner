// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Los modos de limpieza de una página, y el trabajo de cada uno.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import kotlin.math.pow
import org.opencv.core.Size as CvSize

/** How a page is cleaned up. */
enum class Filter {
    /** Colours kept, shadows and the colour of the light removed. */
    COLOR,
    /** Shades of grey, shadows removed. */
    GREY,
    /** Only black and white, for text: the smallest files. */
    BLACK_WHITE,
    /** For whiteboards and blackboards' photos: white background, strong colours. */
    WHITEBOARD,
    /** Only straightened, nothing else changed. */
    ORIGINAL;

    /** Whether the result has one channel (grey or black and white). */
    val grey: Boolean get() = this == GREY || this == BLACK_WHITE
}

/**
 * The cleaning. The paper's light is estimated across the page (what is
 * left once the text is erased by a maximum filter and the rest
 * smoothed), and each pixel divided by it: shadows, uneven light and the
 * colour of the light go, and the paper becomes white. Then each mode
 * adds its own touch.
 *
 * Dividing by an estimate of the background is an old and common method;
 * MakeACopy (Apache-2.0) and LiveEdgeDetection (Apache-2.0), among the
 * scanners studied, do something like it, and their code was only read.
 */
object Enhance {

    /** [bgr] (8 bits, 3 channels) cleaned up: 3 channels, or 1 for [Filter.grey]. */
    fun apply(bgr: Mat, filter: Filter): Mat = when (filter) {
        Filter.ORIGINAL -> bgr.clone()
        Filter.COLOR -> evened(bgr).also { curve(it, 1.25) }
        Filter.GREY -> {
            val even = evened(bgr)
            Mat().also { Imgproc.cvtColor(even, it, Imgproc.COLOR_BGR2GRAY); even.release(); curve(it, 1.4) }
        }
        Filter.BLACK_WHITE -> blackWhite(bgr)
        Filter.WHITEBOARD -> whiteboard(bgr)
    }

    /** Each channel divided by the light of the paper: paper becomes white. */
    fun evened(bgr: Mat): Mat {
        val background = background(bgr)
        val out = Mat()
        // out = bgr / fondo × 255, con saturación en 255
        Core.divide(bgr, background, out, 255.0)
        background.release()
        return out
    }

    // La luz del papel: la imagen reducida, sin texto (filtro de máximo) y suavizada
    private fun background(bgr: Mat): Mat {
        val scale = 256.0 / maxOf(bgr.width(), bgr.height())
        val small = Mat()
        Imgproc.resize(bgr, small, CvSize(), scale, scale, Imgproc.INTER_AREA)
        // A maximum filter of ~1/30 of the page erases letters and lines
        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, CvSize(9.0, 9.0))
        Imgproc.dilate(small, small, kernel)
        kernel.release()
        Imgproc.medianBlur(small, small, 7)
        Imgproc.GaussianBlur(small, small, CvSize(0.0, 0.0), 4.0)
        // Never divide by (almost) zero: a black area stays black
        Core.max(small, Scalar(16.0, 16.0, 16.0), small)
        val big = Mat()
        Imgproc.resize(small, big, bgr.size(), 0.0, 0.0, Imgproc.INTER_LINEAR)
        small.release()
        return big
    }

    // Oscurece los tonos medios (γ > 1) y deja el blanco y el negro
    private fun curve(mat: Mat, gamma: Double) {
        val lut = Mat(1, 256, CvType.CV_8UC1)
        lut.put(0, 0, ByteArray(256) { (255.0 * (it / 255.0).pow(gamma) + 0.5).toInt().toByte() })
        Core.LUT(mat, lut, mat)
        lut.release()
    }

    private fun blackWhite(bgr: Mat): Mat {
        val even = evened(bgr)
        val grey = Mat()
        Imgproc.cvtColor(even, grey, Imgproc.COLOR_BGR2GRAY)
        even.release()
        // With the paper white, one threshold serves the whole page. Otsu's
        // is kept between limits: on a nearly empty page it would go wild.
        val bin = Mat()
        val otsu = Imgproc.threshold(grey, bin, 0.0, 255.0, Imgproc.THRESH_BINARY or Imgproc.THRESH_OTSU)
        Imgproc.threshold(grey, bin, otsu.coerceIn(150.0, 215.0), 255.0, Imgproc.THRESH_BINARY)
        grey.release()
        return bin
    }

    private fun whiteboard(bgr: Mat): Mat {
        val even = evened(bgr)
        // Colores más vivos: la saturación por 1,6
        val hsv = Mat()
        Imgproc.cvtColor(even, hsv, Imgproc.COLOR_BGR2HSV)
        val channels = mutableListOf<Mat>()
        Core.split(hsv, channels)
        Core.multiply(channels[1], Scalar(1.6), channels[1])
        Core.merge(channels, hsv)
        channels.forEach { it.release() }
        Imgproc.cvtColor(hsv, even, Imgproc.COLOR_HSV2BGR)
        hsv.release()
        // Strokes darker, the board white
        curve(even, 1.8)
        return even
    }
}
