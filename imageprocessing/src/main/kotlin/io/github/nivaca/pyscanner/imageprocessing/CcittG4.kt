// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La compresión de fax del grupo 4 del CCITT (recomendación T.6 de la UIT)
 * para las páginas en blanco y negro: cada renglón se codifica por sus
 * diferencias con el anterior, y una página de texto ocupa una fracción de
 * lo que ocuparía en JPEG o en PNG. Los PDF la leen con el filtro
 * CCITTFaxDecode (K = −1). Escrito aquí a partir de la recomendación; las
 * tablas de códigos son las suyas (las de T.4, que T.6 usa también).
 */
package io.github.nivaca.pyscanner.imageprocessing

import java.io.ByteArrayOutputStream

object CcittG4 {

    /**
     * [pixels] (row by row, [width] × [height], true for black) compressed
     * with Group 4, ending with the end-of-facsimile-block code.
     */
    fun encode(pixels: BooleanArray, width: Int, height: Int): ByteArray {
        require(pixels.size == width * height) { "not $width × $height pixels" }
        val bits = BitWriter()
        // El renglón de referencia del primero es todo blanco
        var reference = BooleanArray(width)
        val line = BooleanArray(width)
        for (y in 0 until height) {
            System.arraycopy(pixels, y * width, line, 0, width)
            encodeLine(bits, line, reference, width)
            reference = line.copyOf()
        }
        // EOFB: dos EOL seguidos
        bits.write(0x001, 12); bits.write(0x001, 12)
        return bits.bytes()
    }

    private fun encodeLine(bits: BitWriter, line: BooleanArray, reference: BooleanArray, width: Int) {
        var a0 = -1
        var black = false          // el color de a0; un renglón empieza en blanco
        while (true) {
            val a1 = next(line, a0, width)
            val b1 = nextOfColor(reference, a0, !black, width)
            val b2 = next(reference, b1, width)
            if (b2 < a1) {
                // Pass mode: the reference line has a run that ends before a1
                bits.write(0b0001, 4)
                a0 = b2
            } else if (kotlin.math.abs(a1 - b1) <= 3) {
                // Vertical mode: a1 is within three pixels of b1
                val (code, length) = VERTICAL[a1 - b1 + 3]
                bits.write(code, length)
                a0 = a1
                black = !black
            } else {
                // Horizontal mode: two runs written out
                val a2 = next(line, a1, width)
                bits.write(0b001, 3)
                writeRun(bits, a1 - maxOf(a0, 0), black)
                writeRun(bits, a2 - a1, !black)
                a0 = a2
            }
            if (a0 >= width) return
        }
    }

    // El siguiente cambio de color después de a0 (el pixel −1 es blanco)
    private fun next(line: BooleanArray, a0: Int, width: Int): Int {
        var i = a0 + 1
        if (i <= 0) {
            if (width == 0 || line[0]) return 0
            i = 1
        }
        while (i < width && line[i] == line[i - 1]) i++
        return i
    }

    // El siguiente cambio, después de a0, hacia el color dado
    private fun nextOfColor(line: BooleanArray, a0: Int, black: Boolean, width: Int): Int {
        var i = next(line, a0, width)
        while (i < width && line[i] != black) i = next(line, i, width)
        return i
    }

    private fun writeRun(bits: BitWriter, length: Int, black: Boolean) {
        var rest = length
        // Más de 2560: códigos de 2560 repetidos
        while (rest > 2560) { writeCode(bits, EXTENDED_MAKEUP.last()); rest -= 2560 }
        if (rest >= 64) {
            val makeup = rest / 64 * 64
            writeCode(bits, if (makeup >= 1792) EXTENDED_MAKEUP[(makeup - 1792) / 64]
                            else (if (black) BLACK_MAKEUP else WHITE_MAKEUP)[makeup / 64 - 1])
            rest -= makeup
        }
        writeCode(bits, (if (black) BLACK_TERMINATING else WHITE_TERMINATING)[rest])
    }

    private fun writeCode(bits: BitWriter, code: String) = bits.write(code.toInt(2), code.length)

    // Códigos verticales VL3..VR3: (código, longitud)
    private val VERTICAL = listOf(
        0b0000010 to 7, 0b000010 to 6, 0b010 to 3, 0b1 to 1, 0b011 to 3, 0b000011 to 6, 0b0000011 to 7)

    private val WHITE_TERMINATING = """
        00110101 000111 0111 1000 1011 1100 1110 1111 10011 10100 00111 01000 001000 000011 110100 110101
        101010 101011 0100111 0001100 0001000 0010111 0000011 0000100 0101000 0101011 0010011 0100100
        0011000 00000010 00000011 00011010 00011011 00010010 00010011 00010100 00010101 00010110 00010111
        00101000 00101001 00101010 00101011 00101100 00101101 00000100 00000101 00001010 00001011 01010010
        01010011 01010100 01010101 00100100 00100101 01011000 01011001 01011010 01011011 01001010 01001011
        00110010 00110011 00110100""".trim().split(Regex("\\s+"))

    // 64, 128, … 1728
    private val WHITE_MAKEUP = """
        11011 10010 010111 0110111 00110110 00110111 01100100 01100101 01101000 01100111 011001100
        011001101 011010010 011010011 011010100 011010101 011010110 011010111 011011000 011011001
        011011010 011011011 010011000 010011001 010011010 011000 010011011""".trim().split(Regex("\\s+"))

    private val BLACK_TERMINATING = """
        0000110111 010 11 10 011 0011 0010 00011 000101 000100 0000100 0000101 0000111 00000100 00000111
        000011000 0000010111 0000011000 0000001000 00001100111 00001101000 00001101100 00000110111
        00000101000 00000010111 00000011000 000011001010 000011001011 000011001100 000011001101
        000001101000 000001101001 000001101010 000001101011 000011010010 000011010011 000011010100
        000011010101 000011010110 000011010111 000001101100 000001101101 000011011010 000011011011
        000001010100 000001010101 000001010110 000001010111 000001100100 000001100101 000001010010
        000001010011 000000100100 000000110111 000000111000 000000100111 000000101000 000001011000
        000001011001 000000101011 000000101100 000001011010 000001100110 000001100111""".trim().split(Regex("\\s+"))

    private val BLACK_MAKEUP = """
        0000001111 000011001000 000011001001 000001011011 000000110011 000000110100 000000110101
        0000001101100 0000001101101 0000001001010 0000001001011 0000001001100 0000001001101 0000001110010
        0000001110011 0000001110100 0000001110101 0000001110110 0000001110111 0000001010010 0000001010011
        0000001010100 0000001010101 0000001011010 0000001011011 0000001100100 0000001100101""".trim().split(Regex("\\s+"))

    // 1792, 1856, … 2560, los mismos para los dos colores
    private val EXTENDED_MAKEUP = """
        00000001000 00000001100 00000001101 000000010010 000000010011 000000010100 000000010101
        000000010110 000000010111 000000011100 000000011101 000000011110 000000011111""".trim().split(Regex("\\s+"))

    init {
        // Las tablas deben estar completas
        check(WHITE_TERMINATING.size == 64 && BLACK_TERMINATING.size == 64)
        check(WHITE_MAKEUP.size == 27 && BLACK_MAKEUP.size == 27 && EXTENDED_MAKEUP.size == 13)
    }

    // Writes codes bit by bit, the most significant first
    private class BitWriter {
        private val out = ByteArrayOutputStream()
        private var current = 0
        private var count = 0

        fun write(code: Int, length: Int) {
            for (i in length - 1 downTo 0) {
                current = (current shl 1) or ((code shr i) and 1)
                if (++count == 8) { out.write(current); current = 0; count = 0 }
            }
        }

        fun bytes(): ByteArray {
            // El último byte se completa con ceros
            if (count > 0) out.write(current shl (8 - count))
            return out.toByteArray()
        }
    }
}
