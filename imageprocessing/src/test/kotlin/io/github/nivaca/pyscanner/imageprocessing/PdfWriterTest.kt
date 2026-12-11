// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * El PDF escrito a mano: la tabla de referencias apunta a cada objeto, las
 * páginas están todas, y la capa de texto lleva las palabras en UTF-16.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import java.io.ByteArrayOutputStream
import java.util.zip.InflaterInputStream

class PdfWriterTest {

    companion object {
        @BeforeClass @JvmStatic
        fun load() = Scenes.loadOpenCv()
    }

    private fun pdf(words: List<Word> = emptyList()): String {
        val buffer = ByteArrayOutputStream()
        PdfWriter(buffer, "Prueba ñ").use { w ->
            w.addPage(PdfImages.of(Mat(300, 200, CvType.CV_8UC3, Scalar(200.0, 100.0, 50.0))), 210.0, 297.0)
            val bw = Mat(300, 200, CvType.CV_8UC1, Scalar(255.0))
            org.opencv.imgproc.Imgproc.rectangle(bw, org.opencv.core.Point(20.0, 20.0), org.opencv.core.Point(150.0, 40.0), Scalar(0.0), -1)
            w.addPage(PdfImages.of(bw), 210.0, 297.0, words)
        }
        return String(buffer.toByteArray(), Charsets.ISO_8859_1)
    }

    @Test
    fun crossReferencesPointAtTheirObjects() {
        val text = pdf(listOf(Word("Año", 20, 20, 150, 40)))
        assertTrue(text.startsWith("%PDF-1.5\n"))
        assertTrue(text.endsWith("%%EOF\n"))
        val start = Regex("startxref\n(\\d+)\n").find(text)!!.groupValues[1].toInt()
        assertTrue(text.startsWith("xref\n", start))
        val entries = Regex("(\\d{10}) 00000 n ").findAll(text.substring(start)).map { it.groupValues[1].toInt() }.toList()
        for ((i, offset) in entries.withIndex()) assertTrue("object ${i + 1}", text.startsWith("${i + 1} 0 obj\n", offset))
        // Every /Length is the true length of its stream
        for (m in Regex("/Length (\\d+) >>\nstream\n").findAll(text)) {
            val end = m.range.last + 1 + m.groupValues[1].toInt()
            assertTrue(text.startsWith("\nendstream", end))
        }
    }

    @Test
    fun pagesImagesAndText() {
        val text = pdf(listOf(Word("Año", 20, 20, 150, 40), Word("nuevo", 160, 20, 190, 40)))
        assertTrue(text.contains("/Count 2"))
        assertTrue(text.contains("/Filter /DCTDecode"))
        assertTrue(text.contains("/Filter /CCITTFaxDecode"))
        assertTrue(text.contains("/Title <FEFF0050007200750065006200610020"))
        // La capa de texto va comprimida: se descomprime para mirarla
        val streams = Regex("/Filter /FlateDecode /Length (\\d+) >>\nstream\n").findAll(text).map { m ->
            val from = m.range.last + 1
            InflaterInputStream(text.substring(from, from + m.groupValues[1].toInt()).toByteArray(Charsets.ISO_8859_1).inputStream()).readBytes()
                .toString(Charsets.ISO_8859_1)
        }.toList()
        val content = streams.first { it.contains("BT 3 Tr") }
        // "Año " y "nuevo" en UTF-16
        assertTrue(content, content.contains("<004100F1006F0020>"))
        // "nuevo", the last of its line, without a space
        assertTrue(content, content.contains("<006E007500650076006F>"))
        assertEquals(1, Regex("/Subtype /Type0").findAll(text).count())
    }

    @Test
    fun withoutWordsThereIsNoFont() {
        assertTrue(!pdf().contains("/Font"))
    }
}
