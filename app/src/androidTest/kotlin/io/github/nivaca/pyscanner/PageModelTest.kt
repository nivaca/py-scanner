// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * El modelo de verdad, con LiteRT, en el teléfono o el emulador: sobre una
 * foto dibujada (una página con renglones en una mesa oscura, en
 * perspectiva) debe hallar la página con sus esquinas en su sitio.
 */
package io.github.nivaca.pyscanner

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.nivaca.pyscanner.imageprocessing.ModelDetector
import io.github.nivaca.pyscanner.imageprocessing.PageDetector
import io.github.nivaca.pyscanner.imageprocessing.Point
import io.github.nivaca.pyscanner.imageprocessing.Quad
import io.github.nivaca.pyscanner.imageprocessing.Source
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import org.opencv.core.Point as CvPoint

@RunWith(AndroidJUnit4::class)
class PageModelTest {

    // The page's corners in a 640 × 480 photo
    private val page = Quad(Point(180.0, 48.0), Point(473.0, 67.0), Point(512.0, 441.0), Point(128.0, 423.0))

    private fun photo(): Mat {
        // Mesa marrón oscura, página A4 con renglones encima
        val image = Mat(480, 640, CvType.CV_8UC3, Scalar(70.0, 50.0, 35.0))
        val sheet = Mat(842, 595, CvType.CV_8UC3, Scalar(245.0, 245.0, 240.0))
        for (y in 80 until 780 step 22) {
            Imgproc.rectangle(sheet, CvPoint(60.0, y.toDouble()), CvPoint(380.0 + (y * 37) % 140, y + 9.0), Scalar(30.0, 30.0, 30.0), -1)
        }
        val from = MatOfPoint2f(CvPoint(0.0, 0.0), CvPoint(595.0, 0.0), CvPoint(595.0, 842.0), CvPoint(0.0, 842.0))
        val to = MatOfPoint2f(*page.corners.map { CvPoint(it.x, it.y) }.toTypedArray())
        Imgproc.warpPerspective(sheet, image, Imgproc.getPerspectiveTransform(from, to), image.size(),
            Imgproc.INTER_LINEAR, org.opencv.core.Core.BORDER_TRANSPARENT)
        return image
    }

    @Test
    fun theModelFindsThePage() {
        assertTrue(OpenCVLoader.initLocal())
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val model = PageModel.load(context)
        assertNotNull("the model did not load", model)
        model!!.use {
            val rgb = photo()
            val started = System.nanoTime()
            val found = ModelDetector.detect(it.probabilities(rgb), ModelDetector.SIZE, ModelDetector.SIZE)
            val millis = (System.nanoTime() - started) / 1_000_000
            assertNotNull("no page found", found)
            // De 256 × 256 a la foto
            val corners = found!!.quad.corners.map { p -> Point(p.x * 640 / 256, p.y * 480 / 256) }
            val error = corners.zip(page.corners).maxOf { (a, b) -> a.distanceTo(b) }
            android.util.Log.i("PageModelTest", "error $error px, confidence ${found.confidence}, $millis ms")
            // 2 % de la diagonal de la foto (800 px)
            assertTrue("corner off by $error px", error < 16.0)
            assertTrue("confidence ${found.confidence}", found.confidence >= PageDetector.TRUSTED)
            assertTrue(found.source == Source.MODEL)
        }
    }
}
