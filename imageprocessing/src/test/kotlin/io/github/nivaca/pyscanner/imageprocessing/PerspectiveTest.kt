// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Enderezar una página dibujada en perspectiva: lo que sale es la página,
 * blanca, con su marca en la esquina de arriba a la izquierda. Corre con
 * el OpenCV de escritorio (openpnp), que tiene la misma API de Java que el
 * de Android.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import org.opencv.core.Point as CvPoint

class PerspectiveTest {

    companion object {
        @BeforeClass
        @JvmStatic
        fun loadOpenCv() {
            // La biblioteca nativa va dentro del jar de openpnp
            nu.pattern.OpenCV.loadLocally()
        }
    }

    // A grey "table" with a white page seen at an angle, and a black mark
    // in the page's top-left corner
    private val page = Quad(Point(140.0, 60.0), Point(460.0, 90.0), Point(500.0, 420.0), Point(90.0, 380.0))

    private fun photo(): Mat {
        val image = Mat(480, 600, CvType.CV_8UC1, Scalar(90.0))
        val outline = MatOfPoint(*page.corners.map { CvPoint(it.x, it.y) }.toTypedArray())
        Imgproc.fillPoly(image, listOf(outline), Scalar(255.0))
        // La marca, un poco hacia dentro desde la esquina
        Imgproc.circle(image, CvPoint(165.0, 90.0), 12, Scalar(0.0), -1)
        return image
    }

    @Test
    fun straightensThePage() {
        val out = Perspective.straighten(photo(), page)
        val size = page.outputSize()
        assertEquals(size.width, out.cols())
        assertEquals(size.height, out.rows())

        // Lejos de la marca y de los bordes, todo es papel blanco
        val inner = out.submat(Rect(out.cols() / 4, out.rows() / 4, out.cols() / 2, out.rows() / 2))
        assertTrue("the middle is paper", Core.mean(inner).`val`[0] > 250)

        // La marca quedó arriba a la izquierda, y en ninguna otra esquina:
        // se mira el píxel más oscuro de cada una (la marca es pequeña, y
        // apenas mueve la media). The outer 3 pixels are left out, where
        // the warp blends paper with the grey table.
        val w = out.cols() / 5
        val h = out.rows() / 5
        fun darkest(x: Int, y: Int) = Core.minMaxLoc(out.submat(Rect(x + 3, y + 3, w - 6, h - 6))).minVal
        assertTrue("mark at top left", darkest(0, 0) < 30)
        assertTrue("no mark at top right", darkest(out.cols() - w, 0) > 240)
        assertTrue("no mark at bottom right", darkest(out.cols() - w, out.rows() - h) > 240)
        assertTrue("no mark at bottom left", darkest(0, out.rows() - h) > 240)
    }

    @Test
    fun cornersInAnyOrderGiveTheSameResult() {
        // Quad.of puts the corners back in order, so the result is the same
        val shuffled = Quad.of(listOf(page.bottomRight, page.topLeft, page.bottomLeft, page.topRight))
        val a = Perspective.straighten(photo(), page)
        val b = Perspective.straighten(photo(), shuffled)
        val diff = Mat()
        Core.absdiff(a, b, diff)
        assertEquals(0, Core.countNonZero(diff))
    }

    @Test
    fun anExplicitSize() {
        // Un A4 a 50 ppp: 413 × 585 píxeles
        val out = Perspective.straighten(photo(), page, Size(413, 585))
        assertEquals(413, out.cols())
        assertEquals(585, out.rows())
    }
}
