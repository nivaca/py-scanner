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
    fun softGreyKeepsTheMiddleTones() {
        val soft = Enhance.apply(page(), Filter.SOFT_GREY)
        val grey = Enhance.apply(page(), Filter.GREY)
        assertEquals(1, soft.channels())
        // La sombra se va igual que en gris
        assertTrue(paper(soft, 500)[0] > 235)
        // Pero el texto no se oscurece con la curva: queda más claro que en gris
        for (x in listOf(60, 500)) assertTrue("ink at $x", ink(soft, x)[0] > ink(grey, x)[0] + 5)
    }

    @Test
    fun originalGreyOnlyTurnsGrey() {
        val p = page()
        val out = Enhance.apply(p, Filter.ORIGINAL_GREY)
        assertEquals(1, out.channels())
        // Lo mismo que pasar la foto a gris, nada más
        val expected = Mat()
        Imgproc.cvtColor(p, expected, Imgproc.COLOR_BGR2GRAY)
        val diff = Mat()
        Core.absdiff(expected, out, diff)
        assertEquals(0.0, Core.sumElems(diff).`val`[0], 0.0)
        // La sombra sigue ahí
        assertTrue(paper(out, 60)[0] - paper(out, 500)[0] > 60)
    }

    // Papel blanco con una banda verde de borde nítido (BGR) y sombra hacia la derecha
    private fun banded(band: Scalar, text: Scalar, more: (Mat) -> Unit = {}): Mat {
        val page = Mat(800, 600, CvType.CV_8UC3, Scalar(235.0, 238.0, 240.0))
        Imgproc.rectangle(page, CvPoint(0.0, 300.0), CvPoint(599.0, 500.0), band, -1)
        // Renglones dentro de la banda y fuera
        for (y in listOf(100, 140, 360, 400, 440)) Imgproc.rectangle(page, CvPoint(60.0, y.toDouble()), CvPoint(540.0, y + 8.0), text, -1)
        more(page)
        val shade = Mat(800, 600, CvType.CV_32FC3)
        for (x in 0 until 600) {
            val f = 1.0 - 0.4 * x / 599
            Imgproc.line(shade, CvPoint(x.toDouble(), 0.0), CvPoint(x.toDouble(), 799.0), Scalar(f, f, f))
        }
        page.convertTo(page, CvType.CV_32FC3)
        Core.multiply(page, shade, page)
        page.convertTo(page, CvType.CV_8UC3)
        return page
    }

    @Test
    fun colourKeepsAPrintedBand() {
        val out = Enhance.apply(banded(Scalar(60.0, 150.0, 40.0), Scalar(30.0, 30.0, 30.0)), Filter.COLOR)
        for (x in listOf(60, 480)) {
            // El papel, blanco también en la sombra
            val p = Core.mean(out.submat(Rect(x, 200, 40, 40))).`val`
            assertTrue("paper at $x: ${p.toList()}", p.take(3).all { it > 225 })
            // La banda sigue verde, y no se aclara a la sombra (antes se volvía casi blanca)
            val b = Core.mean(out.submat(Rect(x, 470, 40, 20))).`val`
            assertTrue("band at $x: ${b.toList()}", b[1] - b[0] > 50 && b[1] - b[2] > 50 && b[0] < 120)
        }
    }

    @Test
    fun blackWhiteKeepsTextOnARow() {
        // Una fila gris de tabla, estrecha (24 puntos), con su texto, bajo la misma sombra
        val page = banded(Scalar(235.0, 238.0, 240.0), Scalar(40.0, 40.0, 40.0)) { p ->
            Imgproc.rectangle(p, CvPoint(0.0, 590.0), CvPoint(599.0, 613.0), Scalar(145.0, 148.0, 150.0), -1)
            Imgproc.rectangle(p, CvPoint(60.0, 598.0), CvPoint(540.0, 605.0), Scalar(30.0, 30.0, 30.0), -1)
        }
        val out = Enhance.apply(page, Filter.BLACK_WHITE)
        for (x in listOf(80, 480)) {
            // El texto negro, y la fila sobre todo blanca: antes se volvía negra entera
            assertEquals("text at $x", 0.0, Core.mean(out.submat(Rect(x, 599, 40, 6))).`val`[0], 1.0)
            val row = (Core.sumElems(out.submat(Rect(x, 590, 40, 8))).`val`[0] +
                Core.sumElems(out.submat(Rect(x, 606, 40, 8))).`val`[0]) / (2 * 40 * 8)
            assertTrue("row at $x: $row", row > 0.5 * 255)
            assertEquals("paper at $x", 255.0, Core.mean(out.submat(Rect(x, 200, 40, 40))).`val`[0], 1.0)
        }
    }

    @Test
    fun blackWhiteKeepsADarkArea() {
        // Una zona negra grande sigue negra, no queda en su contorno
        val out = Enhance.apply(banded(Scalar(30.0, 30.0, 30.0), Scalar(30.0, 30.0, 30.0)), Filter.BLACK_WHITE)
        assertEquals(0.0, Core.mean(out.submat(Rect(200, 320, 200, 160))).`val`[0], 1.0)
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
