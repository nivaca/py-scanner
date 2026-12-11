// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Las proporciones reales: una hoja A4 se proyecta con una cámara de
 * distancia focal conocida, en varias posturas, y de sus cuatro esquinas
 * en la foto debe salir otra vez 210 / 297.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class ProportionsTest {

    private val width = 4000
    private val height = 3000
    private val focal = 3100.0

    // La hoja (en mm) girada (inclinación y giro, en grados), a cierta distancia, vista por la cámara
    private fun photo(tilt: Double, turn: Double, spin: Double, distance: Double = 450.0, w: Double = 210.0, h: Double = 297.0): Quad {
        val a = Math.toRadians(tilt); val b = Math.toRadians(turn); val c = Math.toRadians(spin)
        fun project(x: Double, y: Double): Point {
            // Giro en el plano, luego inclinación sobre x, luego sobre y
            var px = x * cos(c) - y * sin(c); var py = x * sin(c) + y * cos(c); var pz = 0.0
            val y1 = py * cos(a) - pz * sin(a); val z1 = py * sin(a) + pz * cos(a); py = y1; pz = z1
            val x2 = px * cos(b) + pz * sin(b); val z2 = -px * sin(b) + pz * cos(b); px = x2; pz = z2
            pz += distance
            return Point(width / 2 + focal * px / pz, height / 2 + focal * py / pz)
        }
        return Quad.of(listOf(project(-w / 2, -h / 2), project(w / 2, -h / 2), project(w / 2, h / 2), project(-w / 2, h / 2)))
    }

    private val a4 = 210.0 / 297.0

    @Test
    fun withAKnownFocalLength() {
        for ((tilt, turn) in listOf(0.0 to 0.0, 25.0 to 0.0, 0.0 to 30.0, 35.0 to -20.0, -30.0 to 15.0)) {
            val r = Proportions.ratio(photo(tilt, turn, 0.0), width, height, focal)
            assertEquals("tilt $tilt, turn $turn", a4, r, 0.005)
        }
    }

    @Test
    fun withAnEstimatedFocalLength() {
        // Con inclinación en los dos ejes la focal se deduce de la foto
        val r = Proportions.ratio(photo(30.0, 25.0, 0.0), width, height)
        assertEquals(a4, r, 0.01)
    }

    @Test
    fun betterThanTheSimpleRule() {
        // Inclinada 40°: la regla de los lados más largos se equivoca mucho más
        val quad = photo(40.0, 0.0, 0.0)
        val simple = quad.outputSize().let { it.width.toDouble() / it.height }
        val real = Proportions.ratio(quad, width, height, focal)
        assertEquals(a4, real, 0.005)
        assert(kotlin.math.abs(simple - a4) > 0.05) { "simple $simple" }
    }

    @Test
    fun theSizeKeepsEveryDetail() {
        val quad = photo(30.0, 10.0, 0.0)
        val size = Proportions.size(quad, width, height, focal)
        val seen = quad.outputSize()
        assert(size.width >= seen.width - 1 && size.height >= seen.height - 1) { "$size vs $seen" }
        assertEquals(a4, size.width.toDouble() / size.height, 0.01)
    }
}
