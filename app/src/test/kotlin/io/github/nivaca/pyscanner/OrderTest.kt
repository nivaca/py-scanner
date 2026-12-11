// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * El orden de las páginas: mover, llevar al principio o al final,
 * intercalar anversos y reversos, y leer la fecha de una foto.
 */
package io.github.nivaca.pyscanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.TimeZone

class OrderTest {

    private val abc = listOf("a", "b", "c", "d", "e")

    @Test
    fun movesOnePlace() {
        assertEquals(listOf("b", "c", "a", "d", "e"), abc.moved(0, 2))
        assertEquals(listOf("e", "a", "b", "c", "d"), abc.moved(4, 0))
        // Fuera de la lista, nada cambia
        assertEquals(abc, abc.moved(0, 5))
        assertEquals(abc, abc.moved(-1, 2))
    }

    @Test
    fun chosenGoFirstOrLastInTheirOrder() {
        val chosen = setOf("d", "b")
        assertEquals(listOf("b", "d", "a", "c", "e"), abc.chosenFirst { it in chosen })
        assertEquals(listOf("a", "c", "e", "b", "d"), abc.chosenLast { it in chosen })
    }

    @Test
    fun frontsAndBacksTurnedOver() {
        // Fronts 1 2 3, then the stack turned over: backs 3 2 1
        val pages = listOf("f1", "f2", "f3", "b3", "b2", "b1")
        assertEquals(listOf("f1", "b1", "f2", "b2", "f3", "b3"), pages.interleaved(backsReversed = true))
    }

    @Test
    fun frontsAndBacksInOrder() {
        val pages = listOf("f1", "f2", "f3", "b1", "b2", "b3")
        assertEquals(listOf("f1", "b1", "f2", "b2", "f3", "b3"), pages.interleaved(backsReversed = false))
    }

    @Test
    fun oddCountLeavesLastFrontAlone() {
        val pages = listOf("f1", "f2", "f3", "b2", "b1")
        assertEquals(listOf("f1", "b1", "f2", "b2", "f3"), pages.interleaved(backsReversed = true))
        assertEquals(listOf("x"), listOf("x").interleaved(true))
        assertEquals(emptyList<String>(), emptyList<String>().interleaved(false))
    }

    @Test
    fun readsExifDates() {
        // 2026-12-11 15:33:02 at UTC−5 is 20:33:02 UTC
        assertEquals(1797021182000L, exifTime("2026:12:11 15:33:02", "-05:00"))
        // Sin zona, la del teléfono
        val zone = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            assertEquals(1797003182000L, exifTime("2026:12:11 15:33:02", null))
            assertEquals(1797003182000L, exifTime("2026:12:11 15:33:02", "  :  "))
        } finally {
            TimeZone.setDefault(zone)
        }
        assertNull(exifTime(null, null))
        assertNull(exifTime("0000:00:00 00:00:00", null))
        assertNull(exifTime("    :  :     :  :  ", null))
        assertNull(exifTime("2026:13:45 99:00:00", null))
    }
}
