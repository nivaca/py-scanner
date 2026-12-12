// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La luz que recibe el papel en cada punto de la página, estimada solo con
 * el papel: las zonas impresas de color no cuentan, y bajo ellas la luz se
 * rellena con la del papel de alrededor.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import org.opencv.core.Size as CvSize

/**
 * The light on the paper, for [Enhance.evened].
 *
 * On a small copy of the page, the letters are erased (a maximum filter)
 * and the page is cut into areas along its sharp edges. Shadows fade in
 * slowly and leave no such edge, so shaded paper stays joined to the lit
 * paper, whatever the colour of the shade. An area closed off by sharp
 * edges (a printed band, a box, a photo) counts as paper only if enough of
 * it has the paper's colour; and inside the paper, points of a strong
 * colour are print too. The light is then measured on the paper alone and
 * filled in under the rest from the paper around it, at three scales
 * (a normalised convolution).
 */
object PaperLight {

    // El lado mayor de la copia pequeña
    private const val SMALL = 256.0

    // A step of brightness between neighbours above this (in log) is a sharp edge
    private const val WALL = 0.08

    // Distancia de cromaticidad (suma de |r-r'|+|g-g'|+|b-b'|) que aún es "color del papel"
    private const val TOLERANCE = 0.04

    // Distance from grey above which a point is vivid colour, not shade
    private const val VIVID = 0.08

    // Parte mínima de una zona con el color del papel para que sea papel
    private const val SHARE = 0.2

    /** The light on each point of [bgr] (8 bits, 3 channels), as an 8-bit image of the same size. */
    fun of(bgr: Mat): Mat {
        val small = erased(bgr)
        val w = small.width(); val h = small.height(); val n = w * h
        val px = FloatArray(n * 3).also { buf ->
            val bytes = ByteArray(n * 3); small.get(0, 0, bytes)
            for (i in bytes.indices) buf[i] = (bytes[i].toInt() and 0xff).toFloat()
        }
        small.release()

        val (mask, paper) = paperMask(px, w, h)
        val light = filled(px, mask, paper, w, h)

        // De vuelta al tamaño de la página
        val big = Mat()
        Imgproc.resize(light, big, bgr.size(), 0.0, 0.0, Imgproc.INTER_LINEAR)
        light.release()
        return big
    }

    // La copia pequeña sin letras: filtro de máximo y mediana
    private fun erased(bgr: Mat): Mat {
        val scale = SMALL / maxOf(bgr.width(), bgr.height())
        val small = Mat()
        Imgproc.resize(bgr, small, CvSize(), scale, scale, Imgproc.INTER_AREA)
        // A maximum filter of ~1/30 of the page erases letters and lines
        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, CvSize(9.0, 9.0))
        Imgproc.dilate(small, small, kernel)
        kernel.release()
        Imgproc.medianBlur(small, small, 7)
        return small
    }

    /** Which points of the small copy are paper, and the paper's colour (B, G, R). */
    internal fun paperMask(px: FloatArray, w: Int, h: Int): Pair<BooleanArray, FloatArray> {
        val n = w * h
        val lum = FloatArray(n) { (px[3 * it] + px[3 * it + 1] + px[3 * it + 2]) / 3f }

        // El color del papel: la mediana de lo más claro (el 30 %)
        val sorted = lum.sortedArray()
        val bright = sorted[(n * 0.7).toInt().coerceAtMost(n - 1)]
        val half = sorted[n / 2]
        val paper = FloatArray(3) { c ->
            val vals = (0 until n).filter { lum[it] >= bright }.map { px[3 * it + c] }.sorted()
            vals[vals.size / 2]
        }
        val pSum = paper.sum().coerceAtLeast(1f)

        // Bordes nítidos: un salto grande de brillo (en logaritmo) hacia la derecha o abajo
        val logs = FloatArray(n * 3) { ln(max(px[it], 1f)) }
        val walls = Mat(h, w, CvType.CV_8UC1, Scalar(0.0))
        val wallRow = ByteArray(w)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                var step = 0f
                for (c in 0 until 3) {
                    if (x + 1 < w) step = max(step, abs(logs[3 * (i + 1) + c] - logs[3 * i + c]))
                    if (y + 1 < h) step = max(step, abs(logs[3 * (i + w) + c] - logs[3 * i + c]))
                }
                wallRow[x] = if (step > WALL) 1 else 0
            }
            walls.put(y, 0, wallRow)
        }
        // Walls one point thicker, so that areas do not leak through gaps
        val kernel = Mat.ones(3, 3, CvType.CV_8UC1)
        Imgproc.dilate(walls, walls, kernel)
        kernel.release()

        // Las zonas entre bordes, conectadas por los cuatro lados
        val open = Mat()
        Core.compare(walls, Scalar(0.0), open, Core.CMP_EQ)
        walls.release()
        val labels = Mat()
        val count = Imgproc.connectedComponents(open, labels, 4, CvType.CV_32S)
        open.release()
        val label = IntArray(n).also { labels.get(0, 0, it) }
        labels.release()

        // Chromaticity of each point, and how far it is from the paper's
        val far = FloatArray(n)
        val vivid = BooleanArray(n)
        for (i in 0 until n) {
            val s = (px[3 * i] + px[3 * i + 1] + px[3 * i + 2]).coerceAtLeast(1f)
            var dPaper = 0f; var dGrey = 0f
            for (c in 0 until 3) {
                val ch = px[3 * i + c] / s
                dPaper += abs(ch - paper[c] / pSum)
                dGrey += abs(ch - 1f / 3f)
            }
            far[i] = dPaper
            // Color fuerte y lejos del papel: impresión, no sombra
            vivid[i] = dGrey > VIVID && dPaper > 1.5f * TOLERANCE
        }

        // Cada zona es papel si al menos una parte tiene el color del papel y es clara
        val size = IntArray(count); val seeds = IntArray(count)
        for (i in 0 until n) {
            size[label[i]]++
            if (far[i] < TOLERANCE && lum[i] >= half) seeds[label[i]]++
        }
        val good = BooleanArray(count) { it != 0 && seeds[it] >= SHARE * size[it] }
        val mask = BooleanArray(n) { good[label[it]] && !vivid[it] }
        return mask to paper
    }

    // La luz medida en el papel y rellenada bajo lo demás, de lo grueso a lo fino
    private fun filled(px: FloatArray, mask: BooleanArray, paper: FloatArray, w: Int, h: Int): Mat {
        val n = w * h
        val m = Mat(h, w, CvType.CV_32FC1).apply { put(0, 0, FloatArray(n) { if (mask[it]) 1f else 0f }) }
        val dm = Mat(h, w, CvType.CV_32FC3).apply {
            put(0, 0, FloatArray(n * 3) { if (mask[it / 3]) px[it] else 0f })
        }
        // Start from the paper's colour everywhere
        val out = FloatArray(n * 3) { paper[it % 3] }
        val den = Mat(); val num = Mat()
        val d = FloatArray(n); val s = FloatArray(n * 3)
        for (sigma in doubleArrayOf(48.0, 16.0, 4.0)) {
            Imgproc.GaussianBlur(m, den, CvSize(0.0, 0.0), sigma)
            Imgproc.GaussianBlur(dm, num, CvSize(0.0, 0.0), sigma)
            den.get(0, 0, d); num.get(0, 0, s)
            for (i in 0 until n) {
                // Cuanto papel hay cerca decide cuánto vale esta escala
                val weight = (d[i] / 0.2f).coerceIn(0f, 1f)
                if (weight == 0f) continue
                val dd = max(d[i], 1e-6f)
                for (c in 0 until 3) out[3 * i + c] = s[3 * i + c] / dd * weight + out[3 * i + c] * (1 - weight)
            }
        }
        m.release(); dm.release(); den.release(); num.release()

        // A last light smoothing; never divide by (almost) zero
        val light = Mat(h, w, CvType.CV_32FC3).apply { put(0, 0, out) }
        Imgproc.GaussianBlur(light, light, CvSize(0.0, 0.0), 1.5)
        Core.max(light, Scalar(16.0, 16.0, 16.0), light)
        val eight = Mat()
        light.convertTo(eight, CvType.CV_8UC3)
        light.release()
        return eight
    }
}
