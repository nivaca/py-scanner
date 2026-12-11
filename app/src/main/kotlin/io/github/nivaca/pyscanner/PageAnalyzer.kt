// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * El análisis de cada cuadro de la cámara: busca la página con el modelo y,
 * si este no la ve clara, con el método clásico; suaviza el contorno de un
 * cuadro a otro y lo entrega en coordenadas de 0 a 1 de la zona visible,
 * listas para dibujarlas sobre la vista previa.
 */
package io.github.nivaca.pyscanner

import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import io.github.nivaca.pyscanner.imageprocessing.ClassicDetector
import io.github.nivaca.pyscanner.imageprocessing.Detection
import io.github.nivaca.pyscanner.imageprocessing.ModelDetector
import io.github.nivaca.pyscanner.imageprocessing.PageDetector
import io.github.nivaca.pyscanner.imageprocessing.Point
import io.github.nivaca.pyscanner.imageprocessing.Quad
import io.github.nivaca.pyscanner.imageprocessing.Stabilizer
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.imgproc.Imgproc

/** A page outline in the visible area, with corners from 0 to 1, and who found it. */
data class Outline(val quad: Quad, val detection: Detection)

class PageAnalyzer(
    private val model: PageModel?,
    private val onOutline: (Outline?) -> Unit,
) : ImageAnalysis.Analyzer {

    private val stabilizer = Stabilizer()

    // Tiempos de análisis, para el registro (adb logcat -s PageAnalyzer)
    private var frames = 0
    private var nanos = 0L

    override fun analyze(image: ImageProxy) {
        val started = System.nanoTime()
        // CameraX espera a que se cierre el cuadro para mandar el siguiente
        image.use { onOutline(outline(it)) }
        nanos += System.nanoTime() - started
        // Every 30 frames, the mean time of one
        if (++frames == 30) {
            Log.d("PageAnalyzer", "%.0f ms a frame (%dx%d), model %s".format(
                nanos / 30e6, image.width, image.height, if (model != null) "on" else "off"))
            frames = 0; nanos = 0
        }
    }

    private fun outline(image: ImageProxy): Outline? {
        val rgba = toMat(image) ?: return null
        val rgb = Mat()
        val grey = Mat()
        try {
            // Upright, as it is seen on the screen
            rotate(rgba, image.imageInfo.rotationDegrees)
            Imgproc.cvtColor(rgba, rgb, Imgproc.COLOR_RGBA2RGB)
            Imgproc.cvtColor(rgba, grey, Imgproc.COLOR_RGBA2GRAY)
            val width = rgb.width().toDouble()
            val height = rgb.height().toDouble()

            // El modelo trabaja a 256 × 256: se lleva su contorno a la imagen
            val byModel = model?.let { m ->
                ModelDetector.detect(m.probabilities(rgb), ModelDetector.SIZE, ModelDetector.SIZE)?.let {
                    it.copy(quad = scale(it.quad, width / ModelDetector.SIZE, height / ModelDetector.SIZE))
                }
            }
            val found = PageDetector.choose(byModel) { ClassicDetector.detect(grey) }
            // Smoothing in pixels of the analysed image, then to 0..1
            val steady = stabilizer.update(found?.quad) ?: return null
            return Outline(scale(steady, 1 / width, 1 / height), found!!)
        } finally {
            listOf(rgba, rgb, grey).forEach { it.release() }
        }
    }

    // El cuadro en RGBA, recortado a la zona que se ve en la pantalla
    private fun toMat(image: ImageProxy): Mat? {
        val plane = image.planes.firstOrNull() ?: return null
        val full = Mat(image.height, image.width, CvType.CV_8UC4)
        val buffer = plane.buffer.apply { rewind() }
        val rowBytes = image.width * 4
        if (plane.rowStride == rowBytes) {
            val bytes = ByteArray(rowBytes * image.height)
            buffer.get(bytes)
            full.put(0, 0, bytes)
        } else {
            // Rows with padding at the end: copied one by one
            val row = ByteArray(rowBytes)
            for (y in 0 until image.height) {
                buffer.position(y * plane.rowStride)
                buffer.get(row)
                full.put(y, 0, row)
            }
        }
        val crop = image.cropRect
        val cropped = full.submat(Rect(crop.left, crop.top, crop.width(), crop.height())).clone()
        full.release()
        return cropped
    }

    private fun rotate(mat: Mat, degrees: Int) {
        when (degrees) {
            90 -> Core.rotate(mat, mat, Core.ROTATE_90_CLOCKWISE)
            180 -> Core.rotate(mat, mat, Core.ROTATE_180)
            270 -> Core.rotate(mat, mat, Core.ROTATE_90_COUNTERCLOCKWISE)
        }
    }

    private fun scale(q: Quad, sx: Double, sy: Double): Quad {
        val c = q.corners.map { Point(it.x * sx, it.y * sy) }
        return Quad(c[0], c[1], c[2], c[3])
    }
}
