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
    /** Like [GREY], without darkening the middle tones: for pencil and photos. */
    SOFT_GREY,
    /** Only black and white, for text: the smallest files. */
    BLACK_WHITE,
    /** For whiteboards and blackboards' photos: white background, strong colours. */
    WHITEBOARD,
    /** Only straightened, nothing else changed. */
    ORIGINAL,
    /** Only straightened and turned grey: shadows and the paper's tone stay. */
    ORIGINAL_GREY;

    /** Whether the result has one channel (grey or black and white). */
    val grey: Boolean get() = this == GREY || this == SOFT_GREY || this == BLACK_WHITE || this == ORIGINAL_GREY
}

/**
 * The cleaning. The light on the paper is estimated across the page
 * ([PaperLight]: measured on the paper only, so that printed colour is not
 * taken for coloured light), and each pixel divided by it: shadows, uneven
 * light and the colour of the light go, and the paper becomes white. Then
 * each mode adds its own touch.
 *
 * Dividing by an estimate of the background is an old and common method;
 * MakeACopy (Apache-2.0) and LiveEdgeDetection (Apache-2.0), among the
 * scanners studied, do something like it, and their code was only read.
 */
object Enhance {

    /** [bgr] (8 bits, 3 channels) cleaned up: 3 channels, or 1 for [Filter.grey]. */
    fun apply(bgr: Mat, filter: Filter): Mat = when (filter) {
        Filter.ORIGINAL -> bgr.clone()
        // Solo el paso a gris: nada de la luz cambia
        Filter.ORIGINAL_GREY -> Mat().also { Imgproc.cvtColor(bgr, it, Imgproc.COLOR_BGR2GRAY) }
        Filter.COLOR -> evened(bgr).also { curve(it, 1.15) }
        Filter.GREY -> {
            val even = evened(bgr)
            Mat().also { Imgproc.cvtColor(even, it, Imgproc.COLOR_BGR2GRAY); even.release(); curve(it, 1.4) }
        }
        // Los tonos tal cual quedan tras quitar la luz, sin curva
        Filter.SOFT_GREY -> {
            val even = evened(bgr)
            Mat().also { Imgproc.cvtColor(even, it, Imgproc.COLOR_BGR2GRAY); even.release() }
        }
        Filter.BLACK_WHITE -> blackWhite(bgr)
        Filter.WHITEBOARD -> whiteboard(bgr)
    }

    /** Each channel divided by the light of the paper: paper becomes white. */
    fun evened(bgr: Mat): Mat {
        val light = PaperLight.of(bgr)
        val out = Mat()
        // out = bgr / luz × 255, con saturación en 255
        Core.divide(bgr, light, out, 255.0)
        light.release()
        return out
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
        val bin = sauvola(grey)
        // Lo muy oscuro es negro siempre: un fondo negro no se vuelve contorno
        val dark = Mat()
        Core.compare(grey, Scalar(DARK), dark, Core.CMP_LT)
        bin.setTo(Scalar(0.0), dark)
        dark.release(); grey.release()
        return bin
    }

    // Por debajo de esto (de 255), negro sin más
    private const val DARK = 100.0

    /**
     * Sauvola's local threshold (J. Sauvola and M. Pietikäinen, "Adaptive
     * document image binarization", Pattern Recognition 33, 2000): a point
     * is black if darker than `m (1 + k (s / R - 1))`, with `m` and `s` the
     * mean and the deviation around it. Each point is judged against its own
     * surroundings, so text on a grey or coloured band stays, and the band
     * goes white. The statistics are taken at half size (the same result,
     * and a quarter of the memory), on a window of 1/45 of the page.
     */
    internal fun sauvola(grey: Mat, k: Double = 0.15, range: Double = 128.0): Mat {
        val half = Mat()
        Imgproc.resize(grey, half, CvSize(), 0.5, 0.5, Imgproc.INTER_AREA)
        val f = Mat()
        half.convertTo(f, CvType.CV_32F)
        half.release()
        val win = (maxOf(f.width(), f.height()) / 45) or 1
        val size = CvSize(win.toDouble(), win.toDouble())
        // Media y media de los cuadrados en la ventana
        val mean = Mat(); val sq = Mat()
        Imgproc.boxFilter(f, mean, -1, size, org.opencv.core.Point(-1.0, -1.0), true, Core.BORDER_REFLECT)
        Core.multiply(f, f, sq)
        Imgproc.boxFilter(sq, sq, -1, size, org.opencv.core.Point(-1.0, -1.0), true, Core.BORDER_REFLECT)
        // s = sqrt(max(E[x²] - m², 0)), into sq
        Core.multiply(mean, mean, f)
        Core.subtract(sq, f, sq)
        Core.max(sq, Scalar(0.0), sq)
        Core.sqrt(sq, sq)
        // t = m (1 + k (s / R - 1)) = m (1 - k) + m s k / R
        Core.multiply(mean, sq, sq, k / range)
        Core.addWeighted(mean, 1.0 - k, sq, 1.0, 0.0, f)
        mean.release(); sq.release()
        // El umbral a tamaño completo, en 8 bits
        val t = Mat()
        Imgproc.resize(f, t, grey.size(), 0.0, 0.0, Imgproc.INTER_LINEAR)
        f.release()
        t.convertTo(t, CvType.CV_8U)
        val bin = Mat()
        Core.compare(grey, t, bin, Core.CMP_GT)
        t.release()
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
