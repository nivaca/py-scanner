// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Fotos sintéticas para las pruebas de detección: una página con renglones
 * de texto, vista en perspectiva sobre una mesa, con luz desigual y ruido.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import kotlin.random.Random
import org.opencv.core.Point as CvPoint
import org.opencv.core.Size as CvSize

object Scenes {

    fun loadOpenCv() = nu.pattern.OpenCV.loadLocally()

    /** The page's corners in a 960 × 720 photo. */
    val page = Quad(Point(269.0, 72.0), Point(710.0, 101.0), Point(768.0, 662.0), Point(192.0, 634.0))

    /**
     * A grey photo of [page] on a table of brightness [table], with
     * text lines, a shadow growing to the right, and noise.
     */
    fun photo(table: Double = 50.0, seed: Int = 1, quad: Quad = page): Mat {
        val random = Random(seed)
        val image = Mat(720, 960, CvType.CV_8UC1, Scalar(table))
        // La página: un A4 con renglones de largo variable
        val sheet = Mat(842, 595, CvType.CV_8UC1, Scalar(245.0))
        for (y in 80 until 780 step 22) {
            Imgproc.rectangle(sheet, CvPoint(60.0, y.toDouble()), CvPoint(random.nextInt(380, 520).toDouble(), y + 9.0), Scalar(30.0), -1)
        }
        val from = MatOfPoint2f(CvPoint(0.0, 0.0), CvPoint(595.0, 0.0), CvPoint(595.0, 842.0), CvPoint(0.0, 842.0))
        val to = MatOfPoint2f(*quad.corners.map { CvPoint(it.x, it.y) }.toTypedArray())
        val transform = Imgproc.getPerspectiveTransform(from, to)
        Imgproc.warpPerspective(sheet, image, transform, image.size(), Imgproc.INTER_LINEAR, Core.BORDER_TRANSPARENT)
        // Uneven light: 100 % on the left, 70 % on the right
        val shade = Mat(720, 960, CvType.CV_32F)
        val row = FloatArray(960) { 1f - 0.3f * it / 959f }
        for (y in 0 until 720) shade.put(y, 0, row)
        image.convertTo(image, CvType.CV_32F)
        Core.multiply(image, shade, image)
        // Ruido del sensor
        val noise = Mat(720, 960, CvType.CV_32F)
        Core.randn(noise, 0.0, 5.0)
        Core.add(image, noise, image)
        image.convertTo(image, CvType.CV_8U)
        listOf(sheet, from, to, transform, shade, noise).forEach { it.release() }
        return image
    }

    /**
     * A map of probabilities like the model's: 1 inside [quad] (given in
     * the map's coordinates), 0 outside, softened at the border.
     */
    fun probabilities(quad: Quad, width: Int = 256, height: Int = 256): FloatArray {
        val mask = Mat.zeros(height, width, CvType.CV_8UC1)
        Imgproc.fillPoly(mask, listOf(MatOfPoint(*quad.corners.map { CvPoint(it.x, it.y) }.toTypedArray())), Scalar(255.0))
        Imgproc.GaussianBlur(mask, mask, CvSize(5.0, 5.0), 0.0)
        val bytes = ByteArray(width * height)
        mask.get(0, 0, bytes)
        mask.release()
        return FloatArray(bytes.size) { (bytes[it].toInt() and 0xff) / 255f }
    }

    /** The largest distance between matching corners of two quads. */
    fun error(a: Quad, b: Quad) = Stabilizer.distance(a, b)
}
