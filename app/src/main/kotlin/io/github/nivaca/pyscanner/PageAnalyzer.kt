// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * El análisis de cada cuadro de la cámara: busca la página, suaviza el
 * contorno de un cuadro a otro, lleva la cuenta de la foto automática y lo
 * entrega todo en coordenadas de 0 a 1 de la imagen, para dibujarlo encima
 * de la vista previa.
 */
package io.github.nivaca.pyscanner

import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import io.github.nivaca.pyscanner.imageprocessing.AutoShutter
import io.github.nivaca.pyscanner.imageprocessing.PageProcessor
import io.github.nivaca.pyscanner.imageprocessing.Quad
import io.github.nivaca.pyscanner.imageprocessing.Stabilizer
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc

/**
 * What the analysis of a frame found: the outline (corners from 0 to 1),
 * the progress towards an automatic photo, and the frame's width over
 * height, upright.
 */
data class Outline(val quad: Quad?, val progress: Float, val aspect: Float)

class PageAnalyzer(
    private val finder: () -> PageFinder,
    private val auto: () -> Boolean,
    private val onOutline: (Outline) -> Unit,
    private val onShoot: () -> Unit,
) : ImageAnalysis.Analyzer {

    private val stabilizer = Stabilizer()
    private val shutter = AutoShutter()

    // Tiempos de análisis, para el registro (adb logcat -s PageAnalyzer)
    private var frames = 0
    private var nanos = 0L

    override fun analyze(image: ImageProxy) {
        val started = System.nanoTime()
        // CameraX espera a que se cierre el cuadro para mandar el siguiente
        image.use { analyse(it) }
        nanos += System.nanoTime() - started
        // Every 30 frames, the mean time of one
        if (++frames == 30) {
            Log.d("PageAnalyzer", "%.0f ms a frame (%dx%d)".format(nanos / 30e6, image.width, image.height))
            frames = 0; nanos = 0
        }
    }

    private fun analyse(image: ImageProxy) {
        val rgba = toMat(image) ?: return
        val rgb = Mat()
        try {
            // Upright, as it is seen on the screen
            PageProcessor.rotate(rgba, image.imageInfo.rotationDegrees)
            Imgproc.cvtColor(rgba, rgb, Imgproc.COLOR_RGBA2RGB)
            val width = rgb.width().toDouble()
            val height = rgb.height().toDouble()
            val found = finder().find(rgb)
            // Smoothing in pixels of the analysed image, then to 0..1
            val steady = stabilizer.update(found?.quad)
            val state = if (auto()) shutter.update(steady, found?.confidence ?: 0.0, SystemClock.elapsedRealtime())
                        else AutoShutter.State(0f, false)
            onOutline(Outline(steady?.let { PageFinder.scale(it, 1 / width, 1 / height) }, state.progress, (width / height).toFloat()))
            if (state.shoot) onShoot()
        } finally {
            rgba.release(); rgb.release()
        }
    }

    // El cuadro en RGBA, recortado a su zona útil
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
        if (crop.width() == image.width && crop.height() == image.height) return full
        val cropped = full.submat(org.opencv.core.Rect(crop.left, crop.top, crop.width(), crop.height())).clone()
        full.release()
        return cropped
    }
}
