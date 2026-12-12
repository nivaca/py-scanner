// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Cuánto se reduce la foto original al hacer la página: nunca por debajo
 * del tamaño de la página terminada.
 */
package io.github.nivaca.pyscanner

import io.github.nivaca.pyscanner.imageprocessing.Point
import io.github.nivaca.pyscanner.imageprocessing.Quad
import org.junit.Assert.assertEquals
import org.junit.Test

class PhotosTest {

    // Un rectángulo de w × h en la foto
    private fun page(w: Double, h: Double) = Quad(Point(0.0, 0.0), Point(w, 0.0), Point(w, h), Point(0.0, h))

    @Test
    fun aPageOfTwelveMegapixelsIsReadWhole() {
        // Lado de 2900: menos que 3508, sin reducir
        assertEquals(1, Photos.reduction(4000, page(2100.0, 2900.0)))
    }

    @Test
    fun aLargePageIsReducedOnlyWhileItKeepsItsSize() {
        // 8000 / 2 = 4000, still above 3508; 8000 / 4 would not be
        assertEquals(2, Photos.reduction(9216, page(6000.0, 8000.0)))
        assertEquals(4, Photos.reduction(16000, page(11000.0, 15000.0)))
    }

    @Test
    fun aSmallPageInAHugePhotoIsStillRead() {
        // A page that fills little of a 64 MP photo keeps all its pixels
        assertEquals(1, Photos.reduction(8000, page(1500.0, 2000.0)))
        // Pero una foto de más de 8000 se reduce, quepa o no la página
        assertEquals(2, Photos.reduction(12000, page(1500.0, 2000.0)))
        assertEquals(8, Photos.reduction(100000, page(1500.0, 2000.0)))
    }
}
