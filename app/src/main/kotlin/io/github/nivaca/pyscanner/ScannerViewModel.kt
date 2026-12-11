// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * El estado de la app: el documento en curso, la pantalla que se ve, y el
 * trabajo con las páginas (fotos, importaciones, procesado, exportación),
 * que se hace fuera del hilo principal. Las fotos y los resultados van a
 * disco; en memoria solo queda la lista de páginas.
 */
package io.github.nivaca.pyscanner

import android.app.Application
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.nivaca.pyscanner.imageprocessing.Filter
import io.github.nivaca.pyscanner.imageprocessing.PageProcessor
import io.github.nivaca.pyscanner.imageprocessing.PdfImages
import io.github.nivaca.pyscanner.imageprocessing.PdfWriter
import io.github.nivaca.pyscanner.imageprocessing.Point
import io.github.nivaca.pyscanner.imageprocessing.Quad
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.MatOfByte
import org.opencv.core.MatOfInt
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.hypot

/** What the window shows. */
sealed interface Screen {
    data object Camera : Screen
    data object Pages : Screen
    data class PageView(val id: String) : Screen
    data class Corners(val id: String) : Screen
    data object Settings : Screen
}

class ScannerViewModel(app: Application) : AndroidViewModel(app) {

    private val store = DocumentStore(File(app.filesDir, "document"))
    val settings = Settings(app)
    val ocr = Ocr(app)

    var pages by mutableStateOf(store.load())
        private set
    var screen by mutableStateOf<Screen>(Screen.Camera)
    /** Pages being processed now. */
    var busy by mutableStateOf(setOf<String>())
        private set
    /** Grows by one each time a photo is asked for (shutter, volume key, automatic). */
    var shutter by mutableIntStateOf(0)
        private set
    var capturing by mutableStateOf(false)
        private set
    /** An export under way. */
    var exporting by mutableStateOf(false)
        private set
    /** A short message for the person (a string resource), shown once. */
    var message by mutableStateOf<Int?>(null)

    // Dos trabajos a la vez como mucho: el teléfono sigue fluido
    private val work = Dispatchers.Default.limitedParallelism(2)

    @Volatile private var finderOrNull: PageFinder? = null
    /** Loaded once, on first use (the model takes a moment). */
    val finder: PageFinder
        get() = finderOrNull ?: synchronized(this) {
            finderOrNull ?: PageFinder(PageModel.load(getApplication())).also { finderOrNull = it }
        }

    init {
        store.sweep(pages)
        // Páginas que quedaron a medias (la app se cerró mientras se procesaban)
        pages.filter { it.result == null || !store.file(it.result).isFile }.forEach { render(it) }
    }

    fun shoot() {
        if (!capturing) shutter++
    }

    fun capturing(on: Boolean) = viewModelScope.launch { capturing = on }

    /**
     * A photo from the camera: [jpeg] as it came, to be turned by
     * [rotation]; [focalMm] and [sensorMm] (its long side) say the focal
     * length in pixels, if the camera told them.
     */
    fun addPhoto(jpeg: ByteArray, rotation: Int, focalMm: Float?, sensorMm: Float?) = viewModelScope.launch {
        val page = withContext(work) {
            val bytes = MatOfByte(*jpeg)
            // Sin aplicar la orientación EXIF del JPEG: el giro lo dice CameraX
            val photo = Imgcodecs.imdecode(bytes, Imgcodecs.IMREAD_COLOR or Imgcodecs.IMREAD_IGNORE_ORIENTATION)
            bytes.release()
            PageProcessor.rotate(photo, rotation)
            val focal = if (focalMm != null && sensorMm != null && sensorMm > 0)
                focalMm.toDouble() / sensorMm * maxOf(photo.width(), photo.height()) else null
            newPage(photo, focal).also { photo.release() }
        }
        capturing = false
        add(page)
    }

    /** Photos chosen in the gallery, in that order. */
    fun import(uris: List<Uri>) = viewModelScope.launch {
        for (uri in uris) {
            val page = withContext(work) { runCatching { importOne(uri) }.getOrNull() }
            if (page != null) add(page) else message = R.string.import_failed
        }
    }

    private fun importOne(uri: Uri): Page {
        val resolver = getApplication<Application>().contentResolver
        // ImageDecoder already turns the picture as its EXIF says
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val long = maxOf(info.size.width, info.size.height)
            // Más de 4000 píxeles no ayudan y llenan la memoria
            if (long > 4000) {
                val s = 4000.0 / long
                decoder.setTargetSize((info.size.width * s).toInt(), (info.size.height * s).toInt())
            }
        }.copy(Bitmap.Config.ARGB_8888, false)
        val rgba = Mat()
        Utils.bitmapToMat(bitmap, rgba)
        bitmap.recycle()
        val photo = Mat()
        Imgproc.cvtColor(rgba, photo, Imgproc.COLOR_RGBA2BGR)
        rgba.release()
        // La focal equivalente en 35 mm, si la foto la trae: f en píxeles =
        // f35 × diagonal en píxeles / diagonal del negativo (43,27 mm)
        val f35 = runCatching {
            resolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, 0) }
        }.getOrNull() ?: 0
        val focal = if (f35 > 0) f35 * hypot(photo.width().toDouble(), photo.height().toDouble()) / 43.27 else null
        return newPage(photo, focal).also { photo.release() }
    }

    // Guarda la foto derecha y busca la página en ella
    private fun newPage(photo: Mat, focal: Double?): Page {
        val id = UUID.randomUUID().toString()
        val name = "$id.jpg"
        store.dir.mkdirs()
        Imgcodecs.imwrite(store.file(name).path, photo, MatOfInt(Imgcodecs.IMWRITE_JPEG_QUALITY, 95))
        val rgb = Mat()
        Imgproc.cvtColor(photo, rgb, Imgproc.COLOR_BGR2RGB)
        val found = finder.find(rgb)
        rgb.release()
        return Page(id, name, photo.width(), photo.height(), found?.quad ?: whole(photo.width(), photo.height()),
            found != null, focal, settings.filter, 0)
    }

    private fun add(page: Page) {
        pages = pages + page
        store.save(pages)
        render(page)
        // Sin contorno, la página se ajusta a mano enseguida
        if (!page.found) screen = Screen.Corners(page.id)
    }

    /** The page with this id, if it is still there. */
    fun page(id: String) = pages.firstOrNull { it.id == id }

    fun photoFile(page: Page) = store.file(page.photo)
    fun resultFile(page: Page) = page.result?.let { store.file(it) }

    fun setCorners(id: String, quad: Quad) = change(id) { it.copy(quad = quad, found = true) }
    fun setFilter(id: String, filter: Filter) = change(id) { it.copy(filter = filter) }
    fun rotate(id: String) = change(id) { it.copy(rotation = (it.rotation + 90) % 360) }

    /** Moves a page by [by] places (−1 earlier, +1 later). */
    fun move(id: String, by: Int) {
        val i = pages.indexOfFirst { it.id == id }
        val j = i + by
        if (i < 0 || j !in pages.indices) return
        pages = pages.toMutableList().apply { add(j, removeAt(i)) }
        store.save(pages)
    }

    fun delete(id: String) {
        val page = page(id) ?: return
        pages = pages.filterNot { it.id == id }
        store.save(pages)
        store.delete(page.photo, page.result, page.words)
    }

    /** Starts a new document: every page and its files go. */
    fun clear() {
        val old = pages
        pages = emptyList()
        store.save(pages)
        old.forEach { store.delete(it.photo, it.result, it.words) }
        screen = Screen.Camera
    }

    // Cambia una página y la vuelve a procesar
    private fun change(id: String, how: (Page) -> Page) {
        val old = page(id) ?: return
        val new = how(old).copy(result = null, words = null)
        pages = pages.map { if (it.id == id) new else it }
        store.save(pages)
        // El resultado anterior ya no sirve
        store.delete(old.result, old.words)
        render(new)
    }

    /** Makes the finished page (and its words, if text is recognised) in the background. */
    fun render(page: Page) = viewModelScope.launch {
        busy = busy + page.id
        val made = withContext(work) {
            runCatching {
                val photo = Imgcodecs.imread(store.file(page.photo).path)
                val out = PageProcessor.process(photo, page.quad, page.focal, page.filter, page.rotation)
                photo.release()
                val stamp = System.nanoTime()
                // El blanco y negro sin pérdidas, en PNG; lo demás en JPEG
                val name = if (page.filter == Filter.BLACK_WHITE) "${page.id}-$stamp.png" else "${page.id}-$stamp.jpg"
                Imgcodecs.imwrite(store.file(name).path, out, MatOfInt(Imgcodecs.IMWRITE_JPEG_QUALITY, 90))
                val words = if (settings.recognise) ocr.recognise(out, settings.languages)?.let { text ->
                    "${page.id}-$stamp.words".also { store.file(it).writeText(text) }
                } else null
                out.release()
                name to words
            }.getOrNull()
        }
        busy = busy - page.id
        val now = page(page.id)
        // Si la página cambió mientras tanto, este resultado ya no vale
        if (made != null && now != null && now.copy(result = null, words = null) == page.copy(result = null, words = null)) {
            pages = pages.map { if (it.id == page.id) it.copy(result = made.first, words = made.second) else it }
            store.save(pages)
        } else if (made != null) {
            // Hecho para una página que cambió o se borró entretanto
            store.delete(made.first, made.second)
        }
    }

    /** Recognises the text again on every page (after the languages change). */
    fun recogniseAll() = pages.forEach { change(it.id) { p -> p } }

    /** A file name for exports: scan-2026-12-11-1533. */
    fun baseName(): String = "scan-" + SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.ROOT).format(Date())

    /** Writes the document as a PDF to [out]; false if some page is not ready. */
    suspend fun writePdf(out: OutputStream): Boolean = withContext(work) {
        val ready = pages.map { it to resultFile(it) }
        if (ready.any { it.second?.isFile != true }) return@withContext false
        val longPt = settings.paper.longSideMm * PdfWriter.PT_PER_MM
        PdfWriter(out, baseName()).use { pdf ->
            for ((page, file) in ready) {
                val mat = Imgcodecs.imread(file!!.path, if (page.filter.grey) Imgcodecs.IMREAD_GRAYSCALE else Imgcodecs.IMREAD_COLOR)
                val image = PdfImages.of(mat)
                mat.release()
                // El lado largo de la página es el del papel elegido
                val s = longPt / maxOf(image.width, image.height)
                val words = page.words?.let { Ocr.parse(store.file(it).readText()) } ?: emptyList()
                pdf.addPage(image, image.width * s, image.height * s, words)
            }
        }
        true
    }

    /** Runs an export, with [exporting] true meanwhile. */
    fun export(job: suspend () -> Boolean) = viewModelScope.launch {
        if (exporting) return@launch
        exporting = true
        val ok = runCatching { job() }.getOrDefault(false)
        exporting = false
        message = if (ok) R.string.export_done else R.string.export_failed
    }

    override fun onCleared() {
        finderOrNull?.close()
        ocr.close()
    }

    companion object {
        /** The whole photo, as an outline. */
        fun whole(w: Int, h: Int) = Quad(Point(0.0, 0.0), Point(w - 1.0, 0.0), Point(w - 1.0, h - 1.0), Point(0.0, h - 1.0))
    }
}
