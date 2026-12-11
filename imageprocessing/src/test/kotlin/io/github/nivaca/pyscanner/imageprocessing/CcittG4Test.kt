// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La compresión del grupo 4, comprobada con un decodificador ajeno: el
 * lector de TIFF de Java, que entiende T.6. Las imágenes se envuelven en un
 * TIFF mínimo y deben volver píxel a píxel.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO
import kotlin.random.Random

class CcittG4Test {

    // Un TIFF de una tira con los datos G4 (blanco = 0)
    private fun tiff(data: ByteArray, width: Int, height: Int): ByteArray {
        val tags = listOf(
            intArrayOf(256, 4, width), intArrayOf(257, 4, height), intArrayOf(258, 3, 1),
            intArrayOf(259, 3, 4), intArrayOf(262, 3, 0), intArrayOf(273, 4, 0),
            intArrayOf(277, 3, 1), intArrayOf(278, 4, height), intArrayOf(279, 4, data.size), intArrayOf(293, 4, 0))
        val ifdSize = 2 + tags.size * 12 + 4
        val dataOffset = 8 + ifdSize
        val b = ByteBuffer.allocate(dataOffset + data.size).order(ByteOrder.LITTLE_ENDIAN)
        b.put('I'.code.toByte()).put('I'.code.toByte()).putShort(42).putInt(8)
        b.putShort(tags.size.toShort())
        for ((tag, type, value) in tags) {
            b.putShort(tag.toShort()).putShort(type.toShort()).putInt(1)
            val v = if (tag == 273) dataOffset else value
            if (type == 3) b.putShort(v.toShort()).putShort(0) else b.putInt(v)
        }
        b.putInt(0)
        b.put(data)
        return b.array()
    }

    private fun roundTrip(pixels: BooleanArray, width: Int, height: Int) {
        val encoded = CcittG4.encode(pixels, width, height)
        val image = ImageIO.read(ByteArrayInputStream(tiff(encoded, width, height)))
        val back = BooleanArray(width * height) { image.getRGB(it % width, it / width) and 0xffffff == 0 }
        assertArrayEquals(pixels, back)
    }

    @Test
    fun runsOfEveryLength() {
        // Cada renglón alterna un tramo blanco y uno negro de longitud n,
        // para n de 0 a 2600: todos los códigos de las tablas
        val width = 5300
        val lengths = (0..2600 step 1).toList()
        val height = lengths.size / 4
        val pixels = BooleanArray(width * height)
        for (y in 0 until height) {
            var x = 0
            for (k in 0 until 4) {
                val n = lengths[y * 4 + k] % width
                val black = k % 2 == 1
                for (i in 0 until minOf(n, width - x)) pixels[y * width + x + i] = black
                x += n
                if (x >= width) break
            }
        }
        roundTrip(pixels, width, height)
    }

    @Test
    fun textLikeAndRandomPages() {
        val random = Random(7)
        // Renglones de "letras": muchos cambios pequeños entre una línea y la siguiente
        val w = 640; val h = 400
        val text = BooleanArray(w * h) { i -> val y = i / w; val x = i % w; (y % 24) in 4..15 && ((x * 7 + y / 3) % 11) < 4 }
        roundTrip(text, w, h)
        // Ruido: todos los modos (pasada, vertical, horizontal) en cualquier orden
        roundTrip(BooleanArray(97 * 61) { random.nextInt(5) == 0 }, 97, 61)
        // Casos de borde: todo negro, todo blanco, una columna
        roundTrip(BooleanArray(33 * 9) { true }, 33, 9)
        roundTrip(BooleanArray(33 * 9), 33, 9)
        roundTrip(BooleanArray(1 * 20) { it % 3 == 0 }, 1, 20)
    }

    @Test
    fun aPageOfTextIsSmall() {
        // Una página A4 a 300 ppp con texto ocupa mucho menos que sin comprimir
        val w = 2480; val h = 3508
        val page = BooleanArray(w * h) { i -> val y = i / w; val x = i % w
            x in 200..2280 && (y % 60) in 20..44 && ((x / 17 + y / 60) % 5 != 0) && ((x % 17) < 9) }
        val size = CcittG4.encode(page, w, h).size
        assertTrue("$size bytes", size < w * h / 8 / 20)
    }
}
