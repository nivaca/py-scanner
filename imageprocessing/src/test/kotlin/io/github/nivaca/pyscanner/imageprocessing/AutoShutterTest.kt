// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La foto automática: una sola por página, después de que se quede quieta.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoShutterTest {

    private val q = Quad(Point(0.0, 0.0), Point(10.0, 0.0), Point(10.0, 10.0), Point(0.0, 10.0))

    @Test
    fun oneShotAfterHolding() {
        val s = AutoShutter(hold = 1000)
        assertFalse(s.update(q, 0.9, 0).shoot)
        assertEquals(0.5f, s.update(q, 0.9, 500).progress, 1e-6f)
        assertTrue(s.update(q, 0.9, 1000).shoot)
        // La misma página no se fotografía otra vez
        assertFalse(s.update(q, 0.9, 5000).shoot)
        assertEquals(0f, s.update(q, 0.9, 9000).progress)
    }

    @Test
    fun aNewPageAfterTheOldOneLeaves() {
        val s = AutoShutter(hold = 1000, goneFrames = 3)
        s.update(q, 0.9, 0); assertTrue(s.update(q, 0.9, 1000).shoot)
        repeat(3) { s.update(null, 0.0, 1100L + it) }
        s.update(q, 0.9, 2000)
        assertTrue(s.update(q, 0.9, 3000).shoot)
    }

    @Test
    fun anUnsureOutlineDoesNotCount() {
        val s = AutoShutter(hold = 1000, minConfidence = 0.8)
        s.update(q, 0.5, 0)
        assertFalse(s.update(q, 0.5, 2000).shoot)
        s.update(q, 0.9, 2000)
        assertTrue(s.update(q, 0.9, 3000).shoot)
    }
}
