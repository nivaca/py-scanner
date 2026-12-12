// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Leer la foto original de una página, que nunca se toca: tal como llegó de
 * la cámara o de la galería, en su formato, sin girar. Aquí se decodifica,
 * reducida si conviene, y se pone derecha.
 */
package io.github.nivaca.pyscanner

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import io.github.nivaca.pyscanner.imageprocessing.PageProcessor
import io.github.nivaca.pyscanner.imageprocessing.Quad
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import java.io.File
import kotlin.math.hypot

object Photos {

    // Más que esto de lado mayor no se decodifica: 8000 × 6000 son ya 144 MB
    private const val MOST = 8000

    /**
     * [file] decoded as BGR, reduced by [reduction] (1, 2, 4 or 8), and
     * turned clockwise by [turn] degrees; or null. OpenCV reads JPEG, PNG
     * and WebP (a JPEG already reduced as it decodes); other formats, such
     * as HEIC, go through Android's decoder.
     */
    fun decode(file: File, reduction: Int, turn: Int): Mat? {
        val flag = when (reduction) {
            8 -> Imgcodecs.IMREAD_REDUCED_COLOR_8
            4 -> Imgcodecs.IMREAD_REDUCED_COLOR_4
            2 -> Imgcodecs.IMREAD_REDUCED_COLOR_2
            else -> Imgcodecs.IMREAD_COLOR
        }
        // El giro lo dice la página, no la EXIF del archivo
        var mat = Imgcodecs.imread(file.path, flag or Imgcodecs.IMREAD_IGNORE_ORIENTATION)
        if (mat.empty()) {
            mat.release()
            mat = android(file, reduction) ?: return null
        }
        PageProcessor.rotate(mat, turn)
        return mat
    }

    // Lo que OpenCV no lee: BitmapFactory, que tampoco aplica la EXIF
    private fun android(file: File, reduction: Int): Mat? {
        val options = BitmapFactory.Options().apply {
            inSampleSize = reduction
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = BitmapFactory.decodeFile(file.path, options) ?: return null
        val rgba = Mat()
        Utils.bitmapToMat(bitmap, rgba)
        bitmap.recycle()
        val bgr = Mat()
        Imgproc.cvtColor(rgba, bgr, Imgproc.COLOR_RGBA2BGR)
        rgba.release()
        return bgr
    }

    /**
     * How much the photo can be reduced as it is read for the finished page.
     * Not at all while the page in it would come out under
     * [PageProcessor.MAX_SIDE], the size of the finished page anyway; and
     * enough that a very large photo fits in memory.
     */
    fun reduction(longSide: Int, quad: Quad): Int {
        val c = quad.corners
        // El lado más largo de la página en la foto
        val page = (0 until 4).maxOf { hypot(c[(it + 1) % 4].x - c[it].x, c[(it + 1) % 4].y - c[it].y) }
        var r = 1
        // Reduce while the page keeps the finished size
        while (r < 8 && page / (r * 2) >= PageProcessor.MAX_SIDE) r *= 2
        // Y siempre lo bastante para caber en la memoria
        while (r < 8 && longSide / r > MOST) r *= 2
        return r
    }
}
