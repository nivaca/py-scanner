// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Lo que rodea al modelo: su entrada, su salida y el contorno que se saca
 * de ella. El modelo mismo no corre aquí (eso lo hace LiteRT en el
 * teléfono); los mapas de probabilidad son dibujados.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import org.opencv.core.Point as CvPoint

class ModelDetectorTest {

    companion object {
        @BeforeClass @JvmStatic
        fun load() = Scenes.loadOpenCv()
    }

    // The page of the scenes, in the model's 256 × 256
    private val page = Scenes.page.corners.map { Point(it.x * 256 / 960, it.y * 256 / 720) }.let { Quad(it[0], it[1], it[2], it[3]) }

    @Test
    fun inputIsNormalisedLikeTheTraining() {
        // Un color liso: cada punto vale (c/255 − media) / desviación
        val rgb = Mat(300, 400, CvType.CV_8UC3, Scalar(255.0, 128.0, 0.0))
        val input = ModelDetector.input(rgb)
        assertEquals(256 * 256 * 3, input.size)
        val expected = floatArrayOf((1f - 0.485f) / 0.229f, (128f / 255 - 0.456f) / 0.224f, -0.406f / 0.225f)
        for (i in 0 until 3) assertEquals(expected[i], input[i], 1e-4f)
        // y el último punto igual que el primero
        for (i in 0 until 3) assertEquals(expected[i], input[input.size - 3 + i], 1e-4f)
    }

    @Test
    fun inputKeepsRowsAndColumns() {
        // Left half red, right half blue: the first pixel is red, the last of the first row blue
        val rgb = Mat(256, 256, CvType.CV_8UC3, Scalar(255.0, 0.0, 0.0))
        Imgproc.rectangle(rgb, CvPoint(128.0, 0.0), CvPoint(255.0, 255.0), Scalar(0.0, 0.0, 255.0), -1)
        val input = ModelDetector.input(rgb)
        assertTrue(input[0] > 2f && input[2] < -1f)
        val last = 255 * 3
        assertTrue(input[last] < -1f && input[last + 2] > 2f)
    }

    @Test
    fun logitsBecomeProbabilities() {
        val p = ModelDetector.probabilities(floatArrayOf(-20f, 0f, 20f))
        assertEquals(0f, p[0], 1e-6f); assertEquals(0.5f, p[1], 1e-6f); assertEquals(1f, p[2], 1e-6f)
    }

    @Test
    fun aClearPageIsFoundWithHighConfidence() {
        val found = ModelDetector.detect(Scenes.probabilities(page), 256, 256)
        assertNotNull(found)
        assertTrue("corner off by ${Scenes.error(found!!.quad, page)}", Scenes.error(found.quad, page) < 3.0)
        assertTrue("confidence ${found.confidence}", found.confidence > 0.95)
        assertEquals(Source.MODEL, found.source)
    }

    @Test
    fun aCoveredCornerIsStillFound() {
        // A thumb over the bottom-right corner: the sides still meet there
        val map = Scenes.probabilities(page)
        for (y in 0 until 256) for (x in 0 until 256) {
            if ((x - page.bottomRight.x) * (x - page.bottomRight.x) + (y - page.bottomRight.y) * (y - page.bottomRight.y) < 400) map[y * 256 + x] = 0f
        }
        val found = ModelDetector.detect(map, 256, 256)
        assertNotNull(found)
        assertTrue("corner off by ${Scenes.error(found!!.quad, page)}", Scenes.error(found.quad, page) < 3.0)
    }

    @Test
    fun noPageGivesNothing() {
        assertNull(ModelDetector.detect(FloatArray(256 * 256), 256, 256))
        // Una mancha pequeña tampoco es una página
        val speck = Quad(Point(10.0, 10.0), Point(40.0, 10.0), Point(40.0, 40.0), Point(10.0, 40.0))
        assertNull(ModelDetector.detect(Scenes.probabilities(speck), 256, 256))
    }
}
