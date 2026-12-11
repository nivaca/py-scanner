// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Encontrar la página sin el modelo, con los métodos clásicos de OpenCV:
 * bordes de Canny y contornos de cuatro lados. Es la reserva para cuando el
 * modelo no ve una página clara. Funciona bien con papel claro sobre fondo
 * oscuro y peor con fondos claros o con mucho dibujo, justo donde el modelo
 * es fuerte.
 *
 * El método es el habitual en los escáneres libres estudiados (OpenNoteScanner,
 * CleanSCAN, OSS Document Scanner); aquí está escrito de nuevo.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.imgproc.Imgproc
import org.opencv.core.Size as CvSize

object ClassicDetector {

    // El lado largo de la imagen de trabajo: basta para hallar los bordes
    // de una página y es rápido en un teléfono
    private const val WORK_SIDE = 480.0

    // Límites de lo que se acepta como página
    private const val MIN_AREA = 0.10
    private const val MAX_COSINE = 0.35

    /**
     * The page in a grey image ([grey], 8 bits, one channel), with its
     * corners in the image's coordinates; or null.
     */
    fun detect(grey: Mat): Detection? {
        val scale = minOf(1.0, WORK_SIDE / maxOf(grey.width(), grey.height()))
        val small = Mat()
        Imgproc.resize(grey, small, CvSize(), scale, scale, Imgproc.INTER_AREA)
        // Blur away the text, so that only the page's edges stay
        Imgproc.GaussianBlur(small, small, CvSize(5.0, 5.0), 0.0)
        try {
            // Two ways of finding edges: Canny, and the border of the bright
            // region (Otsu); the second helps with soft edges
            val best = listOfNotNull(fromEdges(small), fromThreshold(small)).maxByOrNull { it.confidence }
                ?: return null
            return best.copy(quad = best.quad.scaled(1.0 / scale))
        } finally {
            small.release()
        }
    }

    private fun fromEdges(small: Mat): Detection? {
        // Umbrales de Canny a partir de la mediana, que se adaptan a la luz
        val median = median(small)
        val edges = Mat()
        Imgproc.Canny(small, edges, maxOf(10.0, 0.66 * median), minOf(255.0, 1.33 * median).coerceAtLeast(30.0))
        // Join edges broken by shadows or text that touches the border
        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, CvSize(3.0, 3.0))
        Imgproc.dilate(edges, edges, kernel)
        kernel.release()
        return try { bestQuad(edges) } finally { edges.release() }
    }

    private fun fromThreshold(small: Mat): Detection? {
        val bin = Mat()
        Imgproc.threshold(small, bin, 0.0, 255.0, Imgproc.THRESH_BINARY or Imgproc.THRESH_OTSU)
        return try { bestQuad(bin) } finally { bin.release() }
    }

    // El mejor contorno de cuatro lados de una imagen binaria
    private fun bestQuad(binary: Mat): Detection? {
        val contours = mutableListOf<MatOfPoint>()
        val hierarchy = Mat()
        Imgproc.findContours(binary, contours, hierarchy, Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE)
        hierarchy.release()
        val imageArea = binary.width().toDouble() * binary.height()
        var best: Detection? = null
        for (contour in contours) {
            val c2f = MatOfPoint2f(*contour.toArray())
            contour.release()
            // Too small: skip before the costly approximation
            if (Imgproc.contourArea(c2f) < MIN_AREA * imageArea) { c2f.release(); continue }
            // Simplify the outline; 2 % of the perimeter keeps the corners
            val approx = MatOfPoint2f()
            Imgproc.approxPolyDP(c2f, approx, 0.02 * Imgproc.arcLength(c2f, true), true)
            val points = approx.toList().map { Point(it.x, it.y) }
            c2f.release(); approx.release()
            if (points.size != 4) continue
            val quad = Quad.of(points)
            if (!quad.isConvex || quad.maxCosine > MAX_COSINE) continue
            val detection = Detection(quad, confidence(quad, imageArea), Source.CLASSIC)
            if (best == null || detection.confidence > best.confidence) best = detection
        }
        return best
    }

    /**
     * How much to trust a quad found by the classic method: more for a
     * large one with angles near right angles, never above 0.8 (the
     * classic method cannot tell a page from a book or a screen).
     */
    fun confidence(quad: Quad, imageArea: Double): Double {
        val size = (quad.area / imageArea).coerceIn(0.0, 1.0)
        val square = 1.0 - quad.maxCosine / MAX_COSINE
        return (0.8 * (0.5 + 0.5 * size) * (0.5 + 0.5 * square)).coerceIn(0.0, 0.8)
    }

    private fun median(grey: Mat): Double {
        // A histogram is quicker than sorting the pixels
        val hist = IntArray(256)
        val bytes = ByteArray(grey.width() * grey.height())
        grey.get(0, 0, bytes)
        for (b in bytes) hist[b.toInt() and 0xff]++
        var seen = 0
        for (v in 0..255) {
            seen += hist[v]
            if (seen * 2 >= bytes.size) return v.toDouble()
        }
        return 127.0
    }
}
