// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * El zoom de la página: el punto entre los dedos se queda quieto, la escala
 * va de 1 a 5, y la página nunca deja ver lo que hay fuera de ella.
 */
package io.github.nivaca.pyscanner

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ZoomTest {

    private fun zoom() = ZoomState().apply { size = IntSize(1000, 2000) }

    @Test
    fun thePointBetweenTheFingersStaysPut() {
        val z = zoom()
        val c = Offset(400f, 600f)
        // Lo que estaba en c, en coordenadas de la página
        val before = (c - z.offset) / z.scale
        z.by(2f, Offset.Zero, c)
        assertEquals(2f, z.scale, 1e-6f)
        val after = (c - z.offset) / z.scale
        assertEquals(before.x, after.x, 1e-3f)
        assertEquals(before.y, after.y, 1e-3f)
    }

    @Test
    fun theScaleStaysBetweenOneAndFive() {
        val z = zoom()
        z.by(20f, Offset.Zero, Offset(500f, 1000f))
        assertEquals(ZoomState.MAX, z.scale, 1e-6f)
        z.by(0.01f, Offset.Zero, Offset(500f, 1000f))
        assertEquals(1f, z.scale, 1e-6f)
        assertFalse(z.zoomed)
        // At 1, nothing to move: the page fills the box
        assertEquals(Offset.Zero, z.offset)
    }

    @Test
    fun thePageAlwaysCoversTheBox() {
        val z = zoom()
        z.by(2f, Offset.Zero, Offset.Zero)
        // Too far right or down: stops at the page's top left corner
        z.by(1f, Offset(5000f, 5000f), Offset.Zero)
        assertEquals(Offset.Zero, z.offset)
        // Demasiado a la izquierda o arriba: el borde opuesto
        z.by(1f, Offset(-5000f, -5000f), Offset.Zero)
        assertEquals(Offset(-1000f, -2000f), z.offset)
        z.reset()
        assertEquals(1f, z.scale, 1e-6f)
        assertEquals(Offset.Zero, z.offset)
    }
}
