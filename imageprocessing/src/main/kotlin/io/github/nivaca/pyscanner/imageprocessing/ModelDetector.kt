// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Encontrar la página con el modelo de segmentación de FairScan
 * (fairscan-segmentation-model 1.2.0, GPL-3.0): una red DeepLabV3+ con
 * MobileNetV2 que, para una foto de 256 × 256, dice de cada punto si es
 * papel. Aquí está todo lo que rodea al modelo, sin Android: preparar su
 * entrada, convertir su salida en probabilidades y sacar de ellas el
 * contorno de la página, con una medida de cuánto fiarse de él. El modelo
 * mismo lo corre la app, con LiteRT.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.imgproc.Imgproc
import kotlin.math.exp
import org.opencv.core.Point as CvPoint
import org.opencv.core.Size as CvSize

/** Which method found a page. */
enum class Source { MODEL, CLASSIC }

/**
 * A page found in an image: its outline, how much to trust it (0 to 1),
 * and the method that found it.
 */
data class Detection(val quad: Quad, val confidence: Double, val source: Source)

object ModelDetector {

    /** The side of the model's square input and output. */
    const val SIZE = 256

    // Los valores con que se entrenó el modelo: los de ImageNet, que usa
    // por omisión A.Normalize() de Albumentations (train.py del modelo)
    private val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    private val STD = floatArrayOf(0.229f, 0.224f, 0.225f)

    /**
     * The model's input for an RGB image ([rgb], 8 bits, 3 channels, any
     * size): resized to 256 × 256 without keeping its proportions (as in
     * the training), then each channel normalised with the mean and
     * standard deviation of ImageNet. Returned in the order the model
     * reads it: row by row, R, G and B for each pixel (NHWC).
     */
    fun input(rgb: Mat): FloatArray {
        require(rgb.type() == CvType.CV_8UC3) { "an RGB image of 8 bits is needed" }
        val small = Mat()
        // Bilinear, like A.Resize in the training
        Imgproc.resize(rgb, small, CvSize(SIZE.toDouble(), SIZE.toDouble()), 0.0, 0.0, Imgproc.INTER_LINEAR)
        val bytes = ByteArray(SIZE * SIZE * 3)
        small.get(0, 0, bytes)
        small.release()
        val out = FloatArray(bytes.size)
        for (i in bytes.indices) {
            // (los bytes de Java tienen signo: 0..255 con «and 0xff»)
            val c = i % 3
            out[i] = ((bytes[i].toInt() and 0xff) / 255f - MEAN[c]) / STD[c]
        }
        return out
    }

    /**
     * The probabilities of paper from the model's output. The model ends
     * without a sigmoid (the training applies it apart), so its output
     * is in logits: they become probabilities here, in place.
     */
    fun probabilities(logits: FloatArray): FloatArray {
        for (i in logits.indices) logits[i] = (1.0 / (1.0 + exp(-logits[i].toDouble()))).toFloat()
        return logits
    }

    /**
     * The page in a map of probabilities of [width] × [height] (the
     * model's output, row by row), with its corners in the same
     * coordinates; or null if there is no page-like shape.
     *
     * The map is cut at several levels (0.5, 0.7, 0.9): one helps where
     * the paper fades into a light table, another where a shadow bites
     * into it. At each one the region is cleaned (small holes filled,
     * specks removed) and the largest one's outline is fitted with four
     * straight sides (see ContourOrientation.kt). Of these quads, the one
     * that best agrees with the whole map wins.
     *
     * Trying several levels is FairScan's idea (DocumentDetection.kt,
     * when it takes the photo); the score is a different one.
     *
     * Medido con las 180 fotos de validación del conjunto de datos de
     * FairScan (el modelo corrido aparte, en Python): con un solo nivel,
     * 175 páginas halladas, 157 bien (solapamiento ≥ 0,9), media 0,926;
     * con los tres, 178, 159 y 0,945.
     */
    fun detect(probabilities: FloatArray, width: Int, height: Int): Detection? {
        require(probabilities.size == width * height) { "the map is not $width × $height" }
        return LEVELS.mapNotNull { level -> quadAt(probabilities, width, height, level) }
            .map { Detection(it, agreement(it, probabilities, width, height), Source.MODEL) }
            .maxByOrNull { it.confidence }
    }

    private val LEVELS = listOf(0.5f, 0.7f, 0.9f)

    // El contorno de la región más grande con probabilidad ≥ level
    private fun quadAt(probabilities: FloatArray, width: Int, height: Int, level: Float): Quad? {
        val mask = Mat(height, width, CvType.CV_8UC1)
        mask.put(0, 0, ByteArray(probabilities.size) { if (probabilities[it] >= level) -1 else 0 })
        // Close small holes (glare, a dark title), then open to drop specks
        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, CvSize(5.0, 5.0))
        Imgproc.morphologyEx(mask, mask, Imgproc.MORPH_CLOSE, kernel)
        Imgproc.morphologyEx(mask, mask, Imgproc.MORPH_OPEN, kernel)
        kernel.release()

        // Con todos los puntos del borde, que el ajuste de los lados necesita
        val contours = mutableListOf<MatOfPoint>()
        val hierarchy = Mat()
        Imgproc.findContours(mask, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_NONE)
        hierarchy.release(); mask.release()
        val biggest = contours.maxByOrNull { Imgproc.contourArea(it) }
        val area = biggest?.let { Imgproc.contourArea(it) } ?: 0.0
        val points = biggest?.toList()?.map { Point(it.x, it.y) }
        contours.forEach { it.release() }
        // Too small to be a page worth scanning
        if (points == null || area < MIN_AREA * width * height) return null

        val corners = findQuadFromContourOrientation(points) ?: return null
        val quad = Quad.of(corners)
        return if (quad.isConvex && inside(quad, width, height)) quad else null
    }

    /**
     * How well a quad agrees with the map: the overlap (intersection over
     * union) of the quad and the probabilities, taken as soft values. 1
     * when the quad covers exactly the sure paper; lower when it leaves
     * paper out or takes in table.
     */
    fun agreement(quad: Quad, probabilities: FloatArray, width: Int, height: Int): Double {
        val drawn = Mat.zeros(height, width, CvType.CV_8UC1)
        val outline = MatOfPoint(*quad.corners.map { CvPoint(it.x, it.y) }.toTypedArray())
        Imgproc.fillPoly(drawn, listOf(outline), org.opencv.core.Scalar(1.0))
        val inQuad = ByteArray(width * height)
        drawn.get(0, 0, inQuad)
        drawn.release(); outline.release()
        var both = 0.0
        var either = 0.0
        for (i in probabilities.indices) {
            val p = probabilities[i].toDouble()
            // min y max de dos valores entre 0 y 1: intersección y unión
            if (inQuad[i].toInt() != 0) { both += p; either += 1.0 } else either += p
        }
        return if (either == 0.0) 0.0 else both / either
    }

    // A page must cover at least this share of the image
    private const val MIN_AREA = 0.05

    // Las esquinas pueden caer un poco fuera de la imagen (una página
    // cortada por el borde), pero no lejos: eso es un ajuste fallido.
    private fun inside(quad: Quad, width: Int, height: Int): Boolean {
        val margin = 0.1 * maxOf(width, height)
        return quad.corners.all { it.x in -margin..width + margin && it.y in -margin..height + margin }
    }

    /** Intersection over union of the quad and the white region of [mask]. */
    fun overlap(quad: Quad, mask: Mat): Double {
        val drawn = Mat.zeros(mask.size(), CvType.CV_8UC1)
        val outline = MatOfPoint(*quad.corners.map { CvPoint(it.x, it.y) }.toTypedArray())
        Imgproc.fillPoly(drawn, listOf(outline), org.opencv.core.Scalar(255.0))
        val both = Mat()
        val either = Mat()
        Core.bitwise_and(drawn, mask, both)
        Core.bitwise_or(drawn, mask, either)
        val union = Core.countNonZero(either)
        val result = if (union == 0) 0.0 else Core.countNonZero(both).toDouble() / union
        listOf(drawn, outline, both, either).forEach { it.release() }
        return result
    }
}
