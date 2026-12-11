// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La elección entre el modelo y el método clásico, y el suavizado del
 * contorno de un cuadro a otro.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PageDetectorTest {

    private val a = Quad(Point(10.0, 10.0), Point(100.0, 10.0), Point(100.0, 150.0), Point(10.0, 150.0))
    private fun moved(q: Quad, d: Double) = q.corners.map { Point(it.x + d, it.y) }.let { Quad(it[0], it[1], it[2], it[3]) }

    @Test
    fun aClearModelPageSkipsTheClassicMethod() {
        val model = Detection(a, 0.97, Source.MODEL)
        var asked = false
        assertSame(model, PageDetector.choose(model) { asked = true; null })
        assertTrue(!asked)
    }

    @Test
    fun anUnsureModelPageLosesToABetterClassicOne() {
        val model = Detection(a, 0.4, Source.MODEL)
        val classic = Detection(moved(a, 5.0), 0.7, Source.CLASSIC)
        assertSame(classic, PageDetector.choose(model) { classic })
        assertSame(model, PageDetector.choose(model) { null })
        assertNull(PageDetector.choose(null) { null })
    }

    @Test
    fun theOutlineAppearsOnlyOnceSteady() {
        val s = Stabilizer()
        assertNull(s.update(a)); assertNull(s.update(moved(a, 2.0)))
        // third steady frame: shown
        assertEquals(moved(a, 4.0), s.update(moved(a, 4.0)))
        // it then follows half way
        val next = s.update(moved(a, 8.0))!!
        assertEquals(16.0, next.topLeft.x, 1e-9)
    }

    @Test
    fun aJumpOrALossHidesTheOutline() {
        val s = Stabilizer()
        repeat(3) { s.update(a) }
        assertNull(s.update(moved(a, 50.0)))
        repeat(3) { s.update(a) }
        assertNull(s.update(null))
        assertNull(s.update(a))
    }
}
