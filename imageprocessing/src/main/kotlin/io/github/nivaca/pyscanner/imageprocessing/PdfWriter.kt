// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Un PDF de varias páginas, escrito a mano: cada página es una imagen (JPEG
 * tal cual, o blanco y negro con la compresión del grupo 4) y, si se
 * reconoció su texto, una capa de texto invisible encima, para buscarlo y
 * copiarlo. Se escribe de una vez, página a página, sin guardar en memoria
 * más que la página en curso.
 *
 * La capa de texto sigue la forma de la de Tesseract (pdfrenderer.cpp,
 * Apache-2.0; solo leído): una fuente de glifos vacíos, todos del mismo
 * ancho, con códigos que son los mismos de Unicode, y cada palabra estirada
 * (Tz) hasta el ancho de su caja. La fuente, glyphless.ttf, es la de
 * Tesseract (src/api/pdf_ttf.h, © Google Inc., Apache-2.0), copiada.
 */
package io.github.nivaca.pyscanner.imageprocessing

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream

/** An image of a page, as it goes into the PDF. */
sealed class PdfImage(val width: Int, val height: Int) {
    /** JPEG data, in colour ([grey] false) or grey. */
    class Jpeg(val data: ByteArray, width: Int, height: Int, val grey: Boolean) : PdfImage(width, height)
    /** Black and white, compressed with Group 4 (see [CcittG4]). */
    class G4(val data: ByteArray, width: Int, height: Int) : PdfImage(width, height)
}

/** A recognised word: its text and its box in pixels of the page's image. */
data class Word(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int)

class PdfWriter(output: OutputStream, private val title: String? = null) : AutoCloseable {

    private val out = Counting(output)
    private val offsets = mutableMapOf<Int, Long>()
    private val pageIds = mutableListOf<Int>()
    private var nextId = 3                       // 1 el catálogo, 2 el árbol de páginas
    private var fontId: Int? = null
    private var closed = false

    init {
        // La segunda línea, con bytes altos, avisa de que el archivo es binario
        out.write("%PDF-1.5\n%âãÏÓ\n".toByteArray(Charsets.ISO_8859_1))
    }

    /**
     * Adds a page of [widthPt] × [heightPt] points (1/72 inch) filled by
     * [image], with [words] as invisible text over it.
     */
    fun addPage(image: PdfImage, widthPt: Double, heightPt: Double, words: List<Word> = emptyList()) {
        check(!closed)
        val imageId = writeImage(image)
        val font = if (words.isNotEmpty()) font() else null

        // Contenido: la imagen a página completa, y el texto encima
        val content = StringBuilder()
        content.append("q ${n(widthPt)} 0 0 ${n(heightPt)} 0 0 cm /Im0 Do Q\n")
        if (font != null) content.append(textLayer(words, image, widthPt, heightPt))
        val contentId = writeStream(content.toString().toByteArray(Charsets.ISO_8859_1), compress = true)

        val pageId = nextId++
        val fonts = if (font != null) " /Font << /F0 $font 0 R >>" else ""
        writeObject(pageId, "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${n(widthPt)} ${n(heightPt)}]" +
            " /Resources << /XObject << /Im0 $imageId 0 R >>$fonts >> /Contents $contentId 0 R >>")
        pageIds += pageId
    }

    override fun close() {
        if (closed) return
        closed = true
        writeObject(2, "<< /Type /Pages /Kids [${pageIds.joinToString(" ") { "$it 0 R" }}] /Count ${pageIds.size} >>")
        writeObject(1, "<< /Type /Catalog /Pages 2 0 R >>")
        val infoId = nextId++
        val name = title?.let { " /Title ${text(it)}" } ?: ""
        writeObject(infoId, "<< /Producer (py-scanner)$name >>")
        // La tabla de referencias cruzadas: dónde empieza cada objeto
        val xref = out.count
        val count = nextId
        val table = StringBuilder("xref\n0 $count\n0000000000 65535 f \n")
        for (id in 1 until count) table.append(String.format(Locale.ROOT, "%010d 00000 n \n", offsets.getValue(id)))
        table.append("trailer\n<< /Size $count /Root 1 0 R /Info $infoId 0 R >>\nstartxref\n$xref\n%%EOF\n")
        out.write(table.toString().toByteArray(Charsets.ISO_8859_1))
        out.flush()
    }

    private fun writeImage(image: PdfImage): Int = when (image) {
        is PdfImage.Jpeg -> writeStream(image.data, header =
            "/Type /XObject /Subtype /Image /Width ${image.width} /Height ${image.height}" +
            " /ColorSpace /${if (image.grey) "DeviceGray" else "DeviceRGB"} /BitsPerComponent 8 /Filter /DCTDecode")
        is PdfImage.G4 -> writeStream(image.data, header =
            "/Type /XObject /Subtype /Image /Width ${image.width} /Height ${image.height}" +
            " /ColorSpace /DeviceGray /BitsPerComponent 1 /Filter /CCITTFaxDecode" +
            " /DecodeParms << /K -1 /Columns ${image.width} /Rows ${image.height} >>")
    }

    // Los objetos de la fuente sin glifos, una vez por archivo
    private fun font(): Int {
        fontId?.let { return it }
        // Por su ruta completa: R8 puede mover esta clase a otro paquete
        val ttf = PdfWriter::class.java.getResourceAsStream(FONT)?.use { it.readBytes() }
            ?: throw IllegalStateException("$FONT is missing")
        val file = writeStream(ttf, header = "/Length1 ${ttf.size}", compress = true)
        val descriptor = nextId++
        writeObject(descriptor, "<< /Type /FontDescriptor /FontName /GlyphLessFont /Flags 5" +
            " /FontBBox [0 0 500 1000] /ItalicAngle 0 /Ascent 1000 /Descent -1 /CapHeight 1000 /StemV 80 /FontFile2 $file 0 R >>")
        // Every code (CID) drawn with glyph 1, the empty one
        val map = ByteArray(2 * 65536) { if (it % 2 == 1) 1 else 0 }
        val gids = writeStream(map, compress = true)
        val cid = nextId++
        writeObject(cid, "<< /Type /Font /Subtype /CIDFontType2 /BaseFont /GlyphLessFont" +
            " /CIDSystemInfo << /Registry (Adobe) /Ordering (Identity) /Supplement 0 >>" +
            " /FontDescriptor $descriptor 0 R /CIDToGIDMap $gids 0 R /DW 500 >>")
        // Los códigos son los de Unicode (UTF-16): el CMap lo dice
        val cmap = StringBuilder("/CIDInit /ProcSet findresource begin\n12 dict begin\nbegincmap\n" +
            "/CIDSystemInfo << /Registry (Adobe) /Ordering (UCS) /Supplement 0 >> def\n" +
            "/CMapName /Adobe-Identity-UCS def\n/CMapType 2 def\n1 begincodespacerange\n<0000> <FFFF>\nendcodespacerange\n")
        for (first in 0 until 256 step 100) {
            val last = minOf(first + 100, 256)
            cmap.append("${last - first} beginbfrange\n")
            for (high in first until last) cmap.append(String.format(Locale.ROOT, "<%02X00> <%02XFF> <%02X00>\n", high, high, high))
            cmap.append("endbfrange\n")
        }
        cmap.append("endcmap\nCMapName currentdict /CMap defineresource pop\nend\nend\n")
        val toUnicode = writeStream(cmap.toString().toByteArray(Charsets.ISO_8859_1), compress = true)
        val id = nextId++
        writeObject(id, "<< /Type /Font /Subtype /Type0 /BaseFont /GlyphLessFont /Encoding /Identity-H" +
            " /DescendantFonts [$cid 0 R] /ToUnicode $toUnicode 0 R >>")
        fontId = id
        return id
    }

    // Cada palabra en su sitio, invisible (3 Tr), estirada a su ancho
    private fun textLayer(words: List<Word>, image: PdfImage, widthPt: Double, heightPt: Double): String {
        val sx = widthPt / image.width
        val sy = heightPt / image.height
        val text = StringBuilder("BT 3 Tr\n")
        for ((i, word) in words.withIndex()) {
            if (word.text.isBlank()) continue
            val size = ((word.bottom - word.top) * sy).coerceAtLeast(1.0)
            val width = (word.right - word.left) * sx
            // Un espacio tras la palabra, salvo al final de un renglón, para copiar el texto con sus espacios
            val next = words.getOrNull(i + 1)
            val spaced = if (next != null && next.left > word.left && next.top < word.bottom) word.text + " " else word.text
            val glyphs = word.text.length
            // Cada glifo mide medio cuerpo (DW 500)
            val stretch = 100.0 * width / (size * 0.5 * glyphs)
            // La línea de base, un poco por encima del borde de abajo
            val x = word.left * sx
            val y = heightPt - word.bottom * sy + size * 0.15
            text.append("/F0 ${n(size)} Tf ${n(stretch)} Tz 1 0 0 1 ${n(x)} ${n(y)} Tm <${hex(spaced)}> Tj\n")
        }
        text.append("ET\n")
        return text.toString()
    }

    private fun hex(s: String): String {
        val b = StringBuilder()
        for (c in s) b.append(String.format(Locale.ROOT, "%04X", c.code))
        return b.toString()
    }

    private fun writeObject(id: Int, body: String) {
        offsets[id] = out.count
        out.write("$id 0 obj\n$body\nendobj\n".toByteArray(Charsets.ISO_8859_1))
    }

    private fun writeStream(data: ByteArray, header: String = "", compress: Boolean = false): Int {
        val id = nextId++
        val bytes = if (compress) deflate(data) else data
        val filter = if (compress) " /Filter /FlateDecode" else ""
        offsets[id] = out.count
        out.write("$id 0 obj\n<< $header$filter /Length ${bytes.size} >>\nstream\n".toByteArray(Charsets.ISO_8859_1))
        out.write(bytes)
        out.write("\nendstream\nendobj\n".toByteArray(Charsets.ISO_8859_1))
        return id
    }

    private fun deflate(data: ByteArray): ByteArray {
        val buffer = ByteArrayOutputStream()
        DeflaterOutputStream(buffer, Deflater(Deflater.BEST_COMPRESSION)).use { it.write(data) }
        return buffer.toByteArray()
    }

    // Números sin exponente y con punto decimal, sea cual sea el idioma
    private fun n(v: Double) = String.format(Locale.ROOT, "%.3f", v).trimEnd('0').trimEnd('.')

    // A text string of the PDF, in UTF-16 with its mark
    private fun text(s: String) = "<FEFF${hex(s)}>"

    // Cuenta los bytes escritos, para la tabla de referencias
    private class Counting(private val inner: OutputStream) : OutputStream() {
        var count = 0L
        override fun write(b: Int) { inner.write(b); count++ }
        override fun write(b: ByteArray, off: Int, len: Int) { inner.write(b, off, len); count += len }
        override fun flush() = inner.flush()
    }

    companion object {
        private const val FONT = "/io/github/nivaca/pyscanner/imageprocessing/glyphless.ttf"

        /** Points in a millimetre. */
        const val PT_PER_MM = 72.0 / 25.4
    }
}

/** Ways to turn a finished page into the image of a PDF. */
object PdfImages {

    /**
     * [page] (from [PageProcessor], 1 or 3 channels) as a PDF image:
     * Group 4 if it holds only black and white, JPEG of [quality] otherwise.
     */
    fun of(page: org.opencv.core.Mat, quality: Int = 85): PdfImage {
        val w = page.width()
        val h = page.height()
        if (page.channels() == 1 && onlyBlackWhite(page)) {
            val bytes = ByteArray(w * h)
            page.get(0, 0, bytes)
            // Negro: los píxeles por debajo de la mitad
            val black = BooleanArray(bytes.size) { (bytes[it].toInt() and 0xff) < 128 }
            return PdfImage.G4(CcittG4.encode(black, w, h), w, h)
        }
        val jpeg = org.opencv.core.MatOfByte()
        // OpenCV writes BGR as a normal (RGB) JPEG
        org.opencv.imgcodecs.Imgcodecs.imencode(".jpg", page, jpeg,
            org.opencv.core.MatOfInt(org.opencv.imgcodecs.Imgcodecs.IMWRITE_JPEG_QUALITY, quality))
        val data = jpeg.toArray()
        jpeg.release()
        return PdfImage.Jpeg(data, w, h, page.channels() == 1)
    }

    private fun onlyBlackWhite(page: org.opencv.core.Mat): Boolean {
        // Todos los píxeles son 0 o 255
        val other = org.opencv.core.Mat()
        org.opencv.core.Core.inRange(page, org.opencv.core.Scalar(1.0), org.opencv.core.Scalar(254.0), other)
        val none = org.opencv.core.Core.countNonZero(other) == 0
        other.release()
        return none
    }
}
