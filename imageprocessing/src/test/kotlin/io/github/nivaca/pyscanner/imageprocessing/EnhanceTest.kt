// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La limpieza: una página con texto, una sombra a un lado y luz amarilla
 * debe quedar con el papel blanco y parejo y el texto oscuro.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import org.opencv.core.Point as CvPoint

class EnhanceTest {

    companion object {
        @BeforeClass @JvmStatic
        fun load() = Scenes.loadOpenCv()
    }

    // Papel amarillento (BGR) con renglones, oscurecido hacia la derecha hasta el 45 %
    private fun page(): Mat {
        val page = Mat(800, 600, CvType.CV_8UC3, Scalar(170.0, 220.0, 235.0))
        for (y in 60 until 740 step 30) Imgproc.rectangle(page, CvPoint(50.0, y.toDouble()), CvPoint(540.0, y + 10.0), Scalar(40.0, 50.0, 55.0), -1)
        val shade = Mat(800, 600, CvType.CV_32FC3)
        for (x in 0 until 600) {
            val f = 1.0 - 0.55 * x / 599
            Imgproc.line(shade, CvPoint(x.toDouble(), 0.0), CvPoint(x.toDouble(), 799.0), Scalar(f, f, f))
        }
        page.convertTo(page, CvType.CV_32FC3)
        Core.multiply(page, shade, page)
        page.convertTo(page, CvType.CV_8UC3)
        return page
    }

    // La media de una zona sin texto (entre renglones) y de una con texto
    private fun paper(m: Mat, x: Int) = Core.mean(m.submat(Rect(x, 75, 40, 10))).`val`
    private fun ink(m: Mat, x: Int) = Core.mean(m.submat(Rect(x, 62, 40, 6))).`val`

    @Test
    fun colourEvensOutTheLight() {
        val out = Enhance.apply(page(), Filter.COLOR)
        assertEquals(3, out.channels())
        for (x in listOf(60, 300, 500)) {
            val p = paper(out, x)
            // Blanco y neutro: sin la sombra ni el amarillo
            assertTrue("paper at $x: ${p.toList()}", p.take(3).all { it > 235 })
            assertTrue("ink at $x: ${ink(out, x).toList()}", ink(out, x).take(3).all { it < 110 })
        }
    }

    @Test
    fun greyAndBlackWhite() {
        val grey = Enhance.apply(page(), Filter.GREY)
        assertEquals(1, grey.channels())
        assertTrue(paper(grey, 500)[0] > 235 && ink(grey, 500)[0] < 100)
        val bw = Enhance.apply(page(), Filter.BLACK_WHITE)
        assertEquals(1, bw.channels())
        // Solo 0 y 255; el papel blanco y el texto negro también en la sombra
        val other = Mat()
        Core.inRange(bw, Scalar(1.0), Scalar(254.0), other)
        assertEquals(0, Core.countNonZero(other))
        for (x in listOf(60, 500)) {
            assertEquals(255.0, paper(bw, x)[0], 0.0)
            assertEquals(0.0, ink(bw, x)[0], 0.0)
        }
    }

    @Test
    fun originalIsUntouched() {
        val p = page()
        val out = Enhance.apply(p, Filter.ORIGINAL)
        val diff = Mat()
        Core.absdiff(p, out, diff)
        assertEquals(0.0, Core.sumElems(diff).`val`.sum(), 0.0)
    }
}
