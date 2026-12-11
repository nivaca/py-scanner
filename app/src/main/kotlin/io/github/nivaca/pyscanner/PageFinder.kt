// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Encontrar la página en una imagen de cualquier tamaño: con el modelo y,
 * si no está seguro, con el método clásico. Lo usan el análisis de la
 * vista previa y las fotos. El modelo no admite dos llamadas a la vez, así
 * que se usa de una en una.
 */
package io.github.nivaca.pyscanner

import io.github.nivaca.pyscanner.imageprocessing.ClassicDetector
import io.github.nivaca.pyscanner.imageprocessing.Detection
import io.github.nivaca.pyscanner.imageprocessing.ModelDetector
import io.github.nivaca.pyscanner.imageprocessing.PageDetector
import io.github.nivaca.pyscanner.imageprocessing.Point
import io.github.nivaca.pyscanner.imageprocessing.Quad
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc
import org.opencv.core.Size as CvSize

class PageFinder(private val model: PageModel?) : AutoCloseable {

    /** The page in [rgb] (8 bits, 3 channels), in its pixels; or null. */
    fun find(rgb: Mat): Detection? {
        val width = rgb.width().toDouble()
        val height = rgb.height().toDouble()
        val byModel = model?.let { m ->
            val map = synchronized(this) { m.probabilities(rgb) }
            ModelDetector.detect(map, ModelDetector.SIZE, ModelDetector.SIZE)?.let {
                it.copy(quad = scale(it.quad, width / ModelDetector.SIZE, height / ModelDetector.SIZE))
            }
        }
        return PageDetector.choose(byModel) {
            // El método clásico trabaja en gris, y a lo sumo a 480 píxeles
            val grey = Mat()
            val small = Mat()
            val s = minOf(1.0, 960.0 / maxOf(width, height))
            Imgproc.resize(rgb, small, CvSize(), s, s, Imgproc.INTER_AREA)
            Imgproc.cvtColor(small, grey, Imgproc.COLOR_RGB2GRAY)
            small.release()
            ClassicDetector.detect(grey)?.let { it.copy(quad = scale(it.quad, 1 / s, 1 / s)) }.also { grey.release() }
        }
    }

    override fun close() = synchronized(this) { model?.close() ?: Unit }

    companion object {
        fun scale(q: Quad, sx: Double, sy: Double): Quad {
            val c = q.corners.map { Point(it.x * sx, it.y * sy) }
            return Quad(c[0], c[1], c[2], c[3])
        }
    }
}
