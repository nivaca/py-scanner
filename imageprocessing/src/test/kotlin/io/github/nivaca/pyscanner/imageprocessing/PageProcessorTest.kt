// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Cuánto se reduce una foto al descomprimirla para buscar la página: lo
 * más posible, sin bajar de los píxeles que el buscador necesita.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.junit.Assert.assertEquals
import org.junit.Test

class PageProcessorTest {

    @Test
    fun reducesAsMuchAsTheFinderAllows() {
        // 50 MP, 12 MP, 3 MP and the emulator's camera
        assertEquals(8, PageProcessor.reduction(8160))
        assertEquals(4, PageProcessor.reduction(4000))
        assertEquals(2, PageProcessor.reduction(2048))
        assertEquals(1, PageProcessor.reduction(1856))
        // Justo en el límite, y por debajo
        assertEquals(4, PageProcessor.reduction(3840))
        assertEquals(2, PageProcessor.reduction(3839))
        assertEquals(1, PageProcessor.reduction(960))
        assertEquals(1, PageProcessor.reduction(640))
    }
}
