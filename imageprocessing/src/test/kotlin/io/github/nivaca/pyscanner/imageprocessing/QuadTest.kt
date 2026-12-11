// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La geometría de los contornos: el orden de las esquinas (también con la
 * página girada), el área, la convexidad, los ángulos y el tamaño de la
 * página enderezada.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class QuadTest {

    private val tl = Point(10.0, 20.0)
    private val tr = Point(110.0, 20.0)
    private val br = Point(110.0, 220.0)
    private val bl = Point(10.0, 220.0)

    @Test
    fun ordersCornersGivenInAnyOrder() {
        val expected = Quad(tl, tr, br, bl)
        // Las 24 permutaciones de las cuatro esquinas
        val points = listOf(tl, tr, br, bl)
        for (a in points) for (b in points) for (c in points) for (d in points) {
            val given = listOf(a, b, c, d)
            if (given.toSet().size == 4) assertEquals(expected, Quad.of(given))
        }
    }

    @Test
    fun keepsTheOrderOfRotatedPages() {
        // Un rectángulo de 200 × 100 girado de 0° a 85°: la esquina que
        // era la de arriba a la izquierda sigue siéndolo, en sentido horario.
        for (degrees in 0..85 step 5) {
            val angle = degrees * PI / 180
            fun rotated(x: Double, y: Double) =
                Point(500 + x * cos(angle) - y * sin(angle), 500 + x * sin(angle) + y * cos(angle))
            val q = Quad.of(listOf(rotated(100.0, 50.0), rotated(-100.0, -50.0),
                                   rotated(-100.0, 50.0), rotated(100.0, -50.0)))
            // Clockwise on the screen: every turn has the same sign
            assertTrue("at $degrees°", q.isConvex)
            // The top-left corner is the one with the smallest x + y
            assertEquals("at $degrees°", q.corners.minOf { it.x + it.y }, q.topLeft.x + q.topLeft.y, 1e-9)
            // Its two neighbours are the top-right and bottom-left ones
            val next = q.topRight - q.topLeft
            val prev = q.bottomLeft - q.topLeft
            assertTrue("at $degrees°", next.x * prev.y - next.y * prev.x > 0)
        }
    }

    @Test
    fun aDiamondHasAFixedOrder() {
        // A 45° las dos esquinas de arriba empatan en x + y: gana la de
        // menor y, sea cual sea el orden de entrada.
        val top = Point(100.0, 0.0)
        val right = Point(200.0, 100.0)
        val bottom = Point(100.0, 200.0)
        val left = Point(0.0, 100.0)
        val expected = Quad(top, right, bottom, left)
        assertEquals(expected, Quad.of(listOf(left, bottom, right, top)))
        assertEquals(expected, Quad.of(listOf(right, top, left, bottom)))
    }

    @Test
    fun areaConvexityAndAngles() {
        val rect = Quad(tl, tr, br, bl)
        assertEquals(100.0 * 200.0, rect.area, 1e-9)
        assertTrue(rect.isConvex)
        assertEquals(0.0, rect.maxCosine, 1e-12)

        // Una esquina hundida hacia dentro: ya no es convexo
        val dented = Quad(tl, tr, Point(40.0, 60.0), bl)
        assertFalse(dented.isConvex)

        // Corners crossed over: a "bow tie", not convex either
        assertFalse(Quad(tl, br, tr, bl).isConvex)

        // A trapezium, as a page looks when shot from below
        val trapezium = Quad(Point(30.0, 0.0), Point(70.0, 0.0), Point(100.0, 100.0), Point(0.0, 100.0))
        assertTrue(trapezium.isConvex)
        assertTrue(trapezium.maxCosine > 0.25 && trapezium.maxCosine < 0.35)
    }

    @Test
    fun outputSizeTakesTheLongerSides() {
        // Perspective makes the far side shorter; the near one counts
        val q = Quad(Point(20.0, 0.0), Point(80.0, 0.0), Point(100.0, 150.0), Point(0.0, 150.0))
        val size = q.outputSize()
        assertEquals(100, size.width)
        // Los lados inclinados miden √(20² + 150²) ≈ 151,3
        assertEquals(151, size.height)
    }

    @Test
    fun scaling() {
        val q = Quad(tl, tr, br, bl).scaled(2.0)
        assertEquals(Point(20.0, 40.0), q.topLeft)
        assertEquals(Point(220.0, 440.0), q.bottomRight)
    }
}
