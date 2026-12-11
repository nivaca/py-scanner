// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * El método clásico sobre fotos sintéticas: encuentra la página sobre una
 * mesa oscura o media, y no inventa una donde no la hay.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat

class ClassicDetectorTest {

    companion object {
        @BeforeClass @JvmStatic
        fun load() = Scenes.loadOpenCv()
    }

    private fun check(table: Double, seed: Int) {
        val found = ClassicDetector.detect(Scenes.photo(table, seed))
        assertNotNull("no page on a table of $table", found)
        // 1 % of the photo's diagonal (1200 px)
        val error = Scenes.error(found!!.quad, Scenes.page)
        assertTrue("corner off by $error on a table of $table", error < 12.0)
        assertEquals(Source.CLASSIC, found.source)
        assertTrue(found.confidence in 0.3..0.8)
    }

    @Test
    fun aPageOnADarkTable() = check(40.0, 1)

    @Test
    fun aPageOnAMidGreyTable() = check(120.0, 2)

    @Test
    fun aTurnedPage() {
        // La página girada unos 40°
        val turned = Quad(Point(480.0, 60.0), Point(800.0, 330.0), Point(500.0, 680.0), Point(170.0, 400.0))
        val found = ClassicDetector.detect(Scenes.photo(50.0, 3, turned))
        assertNotNull(found)
        assertTrue(Scenes.error(found!!.quad, turned) < 12.0)
    }

    @Test
    fun noiseHasNoPage() {
        val noise = Mat(720, 960, CvType.CV_8UC1)
        Core.randu(noise, 0.0, 255.0)
        val found = ClassicDetector.detect(noise)
        // Nada, o algo en lo que no se confía
        assertTrue(found == null || found.confidence < PageDetector.TRUSTED)
    }
}
