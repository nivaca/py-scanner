// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * El estado de la app: el documento en curso, la pantalla que se ve, y el
 * trabajo con las páginas (fotos, importaciones, procesado, exportación),
 * que se hace fuera del hilo principal. El texto de las páginas se lee
 * aparte, después de que se ven, y nunca con la cámara abierta. Las fotos y los resultados van a
 * disco; en memoria solo queda la lista de páginas. También el orden de
 * las páginas, la selección y el último cambio que se puede deshacer.
 */
package io.github.nivaca.pyscanner

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.nivaca.pyscanner.imageprocessing.Filter
import io.github.nivaca.pyscanner.imageprocessing.PageProcessor
import io.github.nivaca.pyscanner.imageprocessing.PdfImages
import io.github.nivaca.pyscanner.imageprocessing.PdfWriter
import io.github.nivaca.pyscanner.imageprocessing.Quad
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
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
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.hypot

/** What the window shows. */
sealed interface Screen {
    data object Camera : Screen
    data object Pages : Screen
    /** The pages one by one, large, with the tools and the export. */
    data class Review(val id: String) : Screen
    data class Corners(val id: String) : Screen
    data object Settings : Screen
    /** The recognition of the text: whether it is done, and its languages. */
    data object Text : Screen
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
    /** Photos taken whose page is still being looked for. */
    var pending by mutableIntStateOf(0)
        private set
    /** An export under way. */
    var exporting by mutableStateOf(false)
        private set
    /** While an export waits for the text: pages read, of how many. */
    var reading by mutableStateOf<Pair<Int, Int>?>(null)
        private set
    /** A short message for the person (a string resource), shown once. */
    var message by mutableStateOf<Int?>(null)
    /** The pages chosen in the grid, by id; empty when none is. */
    var selected by mutableStateOf(setOf<String>())
    /** The page last shown in the review, to come back to it. */
    var viewed: String? = null
    /** The page the next photo replaces, if one is being taken again. */
    var retake by mutableStateOf<String?>(null)
    /** An import under way: how many photos are done, of how many. */
    var importing by mutableStateOf<Pair<Int, Int>?>(null)
        private set
    /** The last change that can still be undone, if any. */
    var undo by mutableStateOf<Undo?>(null)
        private set

    // Grows when the scan is cancelled: work begun before it adds no page
    private var scan = 0

    // Dos trabajos a la vez como mucho: el teléfono sigue fluido
    private val work = Dispatchers.Default.limitedParallelism(2)
    // Las fotos, de una en una y en orden: las páginas quedan como se tomaron
    private val photos = Dispatchers.Default.limitedParallelism(1)
    // The text is read one page at a time, apart from the images
    private val texts = Dispatchers.Default.limitedParallelism(1)

    // Las descargas de idiomas en curso: siguen aunque se deje la pantalla
    private val fetching = mutableMapOf<String, Job>()

    // Imágenes terminadas cuyo texto no se pudo leer: no se vuelve a intentar
    private var unreadable by mutableStateOf(setOf<String>())

    private val finderOnce = lazy { PageFinder(PageModel.load(getApplication())) }
    /** Loaded once, on first use (the model takes a moment). */
    val finder by finderOnce

    // Cuántos trabajos hay en marcha para cada página (solo en el hilo principal)
    private val rendering = mutableMapOf<String, Int>()

    init {
        store.sweep(pages)
        // Páginas que quedaron a medias (la app se cerró mientras se procesaban)
        pages.filter { it.result == null || !store.file(it.result).isFile }.forEach { render(it) }
        readTexts()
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
        val mine = scan
        // The shutter is free again: this photo is handled while the next is taken
        capturing = false
        pending++
        val page = withContext(photos) { runCatching { cameraPage(jpeg, rotation, focalMm, sensorMm) }.getOrNull() }
        pending--
        when {
            page == null -> message = R.string.photo_failed
            // Tomada mientras se cancelaba el escaneo: no entra
            mine != scan -> store.delete(page.photo)
            else -> add(page)
        }
    }

    /**
     * A page from the camera's JPEG, kept as it came: neither turned nor
     * compressed again, which on a phone took longer than the rest. The
     * page is looked for in a copy that libjpeg decodes already reduced.
     */
    private fun cameraPage(jpeg: ByteArray, rotation: Int, focalMm: Float?, sensorMm: Float?): Page {
        // El tamaño, de la cabecera del JPEG; derecho, si hay que girarlo de lado
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, bounds)
        check(bounds.outWidth > 0 && bounds.outHeight > 0) { "not a JPEG" }
        val sideways = rotation % 180 != 0
        val width = if (sideways) bounds.outHeight else bounds.outWidth
        val height = if (sideways) bounds.outWidth else bounds.outHeight
        val id = newId()
        store.file("$id.jpg").writeBytes(jpeg)
        val flag = when (PageProcessor.reduction(maxOf(width, height))) {
            8 -> Imgcodecs.IMREAD_REDUCED_COLOR_8
            4 -> Imgcodecs.IMREAD_REDUCED_COLOR_4
            2 -> Imgcodecs.IMREAD_REDUCED_COLOR_2
            else -> Imgcodecs.IMREAD_COLOR
        }
        val bytes = MatOfByte(*jpeg)
        // Sin la orientación EXIF del JPEG: el giro lo dice CameraX
        val small = Imgcodecs.imdecode(bytes, flag or Imgcodecs.IMREAD_IGNORE_ORIENTATION)
        bytes.release()
        check(!small.empty()) { "not decoded" }
        PageProcessor.rotate(small, rotation)
        val found = find(small)?.let { PageFinder.scale(it, width.toDouble() / small.width(), height.toDouble() / small.height()) }
        small.release()
        val focal = if (focalMm != null && sensorMm != null && sensorMm > 0)
            focalMm.toDouble() / sensorMm * maxOf(width, height) else null
        return newPage(id, width, height, found, focal, System.currentTimeMillis(), rotation)
    }

    // La página en una foto BGR, en sus píxeles; o null
    private fun find(bgr: Mat): Quad? {
        val rgb = Mat()
        Imgproc.cvtColor(bgr, rgb, Imgproc.COLOR_BGR2RGB)
        return finder.find(rgb)?.quad.also { rgb.release() }
    }

    /** Photos chosen in the gallery, in that order. */
    fun import(uris: List<Uri>) = viewModelScope.launch {
        val mine = scan
        for ((i, uri) in uris.withIndex()) {
            // Cancelado el escaneo, no se importa más
            if (mine != scan) break
            importing = i to uris.size
            val page = withContext(work) { runCatching { importOne(uri) }.getOrNull() }
            when {
                // The photo being read when the scan was cancelled goes too
                mine != scan -> page?.let { store.delete(it.photo) }
                page != null -> add(page)
                else -> message = R.string.import_failed
            }
        }
        if (mine == scan) importing = null
    }

    /**
     * A page from a picture of the gallery, kept as it is: the file copied
     * byte for byte, in its format, and its EXIF turn kept as the page's
     * [Page.turn], as with the camera. Only a picture that Android cannot
     * read here, or one whose EXIF mirrors it, is decoded upright and kept
     * as PNG, which loses nothing more.
     */
    private fun importOne(uri: Uri): Page {
        val resolver = getApplication<Application>().contentResolver
        val ext = when (resolver.getType(uri)) {
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/heic", "image/heif" -> "heic"
            "image/avif" -> "avif"
            else -> null
        }
        val id = newId()
        if (ext != null) {
            val file = store.file("$id.$ext")
            resolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } }
            val kept = runCatching { keptPage(id, file) }.getOrNull()
            if (kept != null) return kept
            file.delete()
        }
        return decodedPage(id, uri)
    }

    // La copia exacta como página; null si no sirve así
    private fun keptPage(id: String, file: File): Page? {
        val exif = runCatching { ExifInterface(file) }.getOrNull()
        // Una imagen en espejo no se endereza con solo girar
        if (exif?.isFlipped == true) return null
        val turn = exif?.rotationDegrees ?: 0
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sideways = turn % 180 != 0
        val width = if (sideways) bounds.outHeight else bounds.outWidth
        val height = if (sideways) bounds.outWidth else bounds.outHeight
        // La página se busca en una copia reducida
        val small = Photos.decode(file, PageProcessor.reduction(maxOf(width, height)), turn) ?: return null
        val found = find(small)?.let { PageFinder.scale(it, width.toDouble() / small.width(), height.toDouble() / small.height()) }
        small.release()
        return newPage(id, width, height, found, focal(exif, width, height), taken(exif), turn, file.name)
    }

    // Lo que no se puede guardar tal cual: derecho y sin pérdidas, en PNG
    private fun decodedPage(id: String, uri: Uri): Page {
        val resolver = getApplication<Application>().contentResolver
        // ImageDecoder already turns (and mirrors) the picture as its EXIF says
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val long = maxOf(info.size.width, info.size.height)
            // Más de 8000 píxeles no caben bien en la memoria
            if (long > 8000) {
                val s = 8000.0 / long
                decoder.setTargetSize((info.size.width * s).toInt(), (info.size.height * s).toInt())
            }
        }.copy(Bitmap.Config.ARGB_8888, false)
        val rgba = Mat()
        Utils.bitmapToMat(bitmap, rgba)
        bitmap.recycle()
        val photo = Mat()
        Imgproc.cvtColor(rgba, photo, Imgproc.COLOR_RGBA2BGR)
        rgba.release()
        val exif = runCatching { resolver.openInputStream(uri)?.use { ExifInterface(it) } }.getOrNull()
        Imgcodecs.imwrite(store.file("$id.png").path, photo)
        val found = find(photo)
        val (width, height) = photo.width() to photo.height()
        photo.release()
        return newPage(id, width, height, found, focal(exif, width, height), taken(exif), 0, "$id.png")
    }

    // La focal equivalente en 35 mm, si la foto la trae: f en píxeles =
    // f35 × diagonal en píxeles / diagonal del negativo (43,27 mm)
    private fun focal(exif: ExifInterface?, width: Int, height: Int): Double? {
        val f35 = exif?.getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, 0) ?: 0
        return if (f35 > 0) f35 * hypot(width.toDouble(), height.toDouble()) / 43.27 else null
    }

    // When it was taken; failing that, when it came in
    private fun taken(exif: ExifInterface?): Long = exif?.let {
        exifTime(it.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL), it.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL))
            ?: exifTime(it.getAttribute(ExifInterface.TAG_DATETIME), it.getAttribute(ExifInterface.TAG_OFFSET_TIME))
    } ?: System.currentTimeMillis()

    // Un nombre nuevo para una página; su foto será «id.jpg» en la carpeta
    private fun newId() = UUID.randomUUID().toString().also { store.dir.mkdirs() }

    /**
     * A new page for the photo «[id].jpg», [width] × [height] once upright:
     * the outline [found] (or the whole photo), the default filter.
     */
    private fun newPage(id: String, width: Int, height: Int, found: Quad?, focal: Double?, taken: Long, turn: Int = 0,
                        photo: String = "$id.jpg") =
        Page(id, photo, width, height, found ?: whole(width, height), found != null, focal, settings.filter, 0,
            taken = taken, turn = turn)

    private fun add(new: Page) {
        // Una foto repetida ocupa el sitio de la anterior, con su filtro
        val old = retake?.let { page(it) }
        retake = null
        if (old != null) {
            val page = new.copy(filter = old.filter)
            // La foto anterior se guarda hasta que ya no se pueda deshacer
            keep()
            undo = Undo(R.string.photo_retaken, 0, pages.map { it.id }, listOf(old), listOf(page.id))
            pages = pages.map { if (it.id == old.id) page else it }
            store.save(pages)
            render(page)
            screen = if (page.found) Screen.Review(page.id) else Screen.Corners(page.id)
            return
        }
        val page = new
        // El primer nombre del documento lleva la fecha en que empezó
        if (pages.isEmpty() && settings.title.isBlank()) settings.title(defaultTitle())
        pages = pages + page
        store.save(pages)
        render(page)
        // Sin contorno, la página se ajusta a mano enseguida; pero no en
        // medio de una serie de fotos, ni lejos de la cámara: entonces lo
        // avisa la revisión
        if (!page.found && pending == 0 && !capturing && screen == Screen.Camera) screen = Screen.Corners(page.id)
    }

    /** The page with this id, if it is still there. */
    fun page(id: String) = pages.firstOrNull { it.id == id }

    fun photoFile(page: Page) = store.file(page.photo)
    fun resultFile(page: Page) = page.result?.let { store.file(it) }

    fun setCorners(id: String, quad: Quad) = change(id) { it.copy(quad = quad, found = true) }
    fun setFilter(id: String, filter: Filter) = change(id) { it.copy(filter = filter) }
    /** The same filter for every page; only those that had another are made again. */
    fun setFilterAll(filter: Filter) = pages.filter { it.filter != filter }.forEach { setFilter(it.id, filter) }
    fun rotate(id: String) = change(id) { it.copy(rotation = (it.rotation + 90) % 360) }

    /** Moves a page by [by] places (−1 earlier, +1 later). */
    fun move(id: String, by: Int) {
        val i = pages.indexOfFirst { it.id == id }
        place(id, i + by)
    }

    /** Puts a page at place [to] (while it is dragged, and by [move]). */
    fun place(id: String, to: Int) {
        val from = pages.indexOfFirst { it.id == id }
        if (from < 0 || to !in pages.indices || from == to) return
        // Un arrastre es su propio deshacer: el cambio anterior ya no se deshace
        keep()
        pages = pages.moved(from, to)
        store.save(pages)
    }

    fun toggle(id: String) {
        selected = if (id in selected) selected - id else selected + id
    }

    fun selectAll() {
        selected = pages.map { it.id }.toSet()
    }

    /** The selected pages first, or last, in the order they had. */
    fun selectedToStart() = arrange(pages.chosenFirst { it.id in selected })
    fun selectedToEnd() = arrange(pages.chosenLast { it.id in selected })

    fun reverse() = arrange(pages.reversed())

    /** Oldest photo first; pages of the same moment keep their order. */
    fun sortByDate() = arrange(pages.sortedBy { it.taken })

    /** See [interleaved]. */
    fun interleave(backsReversed: Boolean) = arrange(pages.interleaved(backsReversed))

    // Un orden nuevo de las mismas páginas, que se puede deshacer
    private fun arrange(new: List<Page>) {
        if (new.map { it.id } == pages.map { it.id }) return
        keep()
        undo = Undo(R.string.order_changed, 0, pages.map { it.id }, emptyList())
        pages = new
        store.save(pages)
    }

    /** Deletes these pages; their files stay until the change cannot be undone. */
    fun delete(ids: Collection<String>) {
        val gone = pages.filter { it.id in ids }
        if (gone.isEmpty()) return
        keep()
        undo = Undo(R.plurals.pages_deleted, gone.size, pages.map { it.id }, gone)
        pages = pages - gone.toSet()
        selected = selected - ids.toSet()
        store.save(pages)
    }

    /** Takes back the last change: the order before it, and the pages it deleted. */
    fun undo() {
        val u = undo ?: return
        undo = null
        val all = (pages + u.removed).associateBy { it.id }
        // Lo que el cambio puso (una foto repetida) se va, con sus archivos
        val dropped = pages.filter { it.id in u.added }
        // Las páginas añadidas después van al final
        pages = u.before.mapNotNull { all[it] } + pages.filter { it.id !in u.before && it.id !in u.added }
        store.save(pages)
        dropped.forEach { store.delete(it.photo, it.result, it.words) }
        // Las que se borraron a medio procesar se procesan otra vez
        u.removed.filter { it.result == null || !store.file(it.result).isFile }.forEach { render(it) }
    }

    /** The last change can no longer be undone: the files of what it deleted go. */
    fun keep() {
        val u = undo ?: return
        undo = null
        u.removed.forEach { store.delete(it.photo, it.result, it.words) }
    }

    /** Starts a new document: every page and its files go, and an import stops. */
    fun clear() {
        scan++
        importing = null
        retake = null
        settings.title("")
        keep()
        val old = pages
        pages = emptyList()
        selected = emptySet()
        store.save(pages)
        old.forEach { store.delete(it.photo, it.result, it.words) }
        screen = Screen.Camera
    }

    // Cambia una página y la vuelve a procesar
    private fun change(id: String, how: (Page) -> Page) {
        val old = page(id) ?: return
        val new = how(old).unmade()
        pages = pages.map { if (it.id == id) new else it }
        store.save(pages)
        // El resultado anterior ya no sirve
        store.delete(old.result, old.words)
        render(new)
    }

    /**
     * Makes the finished page in the background, and shows it as soon as it
     * is there; its text is read later, by [readTexts]. Work for a page that
     * has changed since is left undone: a page turned three times quickly
     * is made once or twice, not three times.
     */
    fun render(page: Page) = viewModelScope.launch {
        rendering[page.id] = (rendering[page.id] ?: 0) + 1
        busy = busy + page.id
        val made = withContext(work) {
            // Borrada, cambiada otra vez o cancelado el escaneo mientras esperaba su turno
            if (!stillAs(page)) return@withContext null
            runCatching { make(page) }.getOrNull()
        }
        // The page is busy while any of its work goes on
        val left = rendering.getValue(page.id) - 1
        if (left > 0) rendering[page.id] = left else { rendering.remove(page.id); busy = busy - page.id }
        if (made != null && stillAs(page)) {
            pages = pages.map { if (it.id == page.id) it.copy(result = made, words = null) else it }
            store.save(pages)
        } else if (made != null) {
            // Hecho para una página que cambió o se borró entretanto
            store.delete(made)
        }
    }

    // La página terminada, como archivo de la carpeta
    private fun make(page: Page): String {
        // The original photo, made upright here; reduced only where nothing is lost
        val r = Photos.reduction(maxOf(page.photoWidth, page.photoHeight), page.quad)
        val photo = checkNotNull(Photos.decode(store.file(page.photo), r, page.turn)) { "photo not decoded" }
        // Las esquinas y la focal, en los píxeles de lo decodificado
        val sx = photo.width().toDouble() / page.photoWidth
        val sy = photo.height().toDouble() / page.photoHeight
        val out = PageProcessor.process(photo, PageFinder.scale(page.quad, sx, sy), page.focal?.times(sx), page.filter, page.rotation)
        photo.release()
        try {
            val stamp = System.nanoTime()
            // El blanco y negro sin pérdidas, en PNG; lo demás en JPEG
            val name = if (page.filter == Filter.BLACK_WHITE) "${page.id}-$stamp.png" else "${page.id}-$stamp.jpg"
            Imgcodecs.imwrite(store.file(name).path, out, MatOfInt(Imgcodecs.IMWRITE_JPEG_QUALITY, 90))
            return name
        } finally {
            out.release()
        }
    }

    // Whether the page is still there and as it was when its work began
    private fun stillAs(page: Page) = page(page.id)?.unmade() == page.unmade()

    /**
     * Reads the text of the pages, for ever, one page at a time, each once
     * its image is made. Never while the camera is open, which wants the
     * processor for itself, unless an export waits for the text.
     */
    private fun readTexts() = viewModelScope.launch {
        while (true) {
            val page = snapshotFlow { toRead() }.filterNotNull().first()
            read(page)
        }
    }

    // La próxima página sin texto, si es momento de leerla
    private fun toRead(): Page? {
        if (!settings.recognise) return null
        // Mientras se eligen los idiomas tampoco: se leería con los de un momento
        if (!exporting && (screen == Screen.Camera || screen == Screen.Settings || screen == Screen.Text)) return null
        return pages.firstOrNull { it.result != null && it.words == null && it.result !in unreadable }
    }

    // Lee el texto de la imagen terminada de una página y lo guarda con ella
    private suspend fun read(page: Page) {
        val result = page.result ?: return
        val languages = settings.languages
        val words = withContext(texts) {
            runCatching {
                val mat = Imgcodecs.imread(store.file(result).path,
                    if (page.filter.grey) Imgcodecs.IMREAD_GRAYSCALE else Imgcodecs.IMREAD_COLOR)
                try {
                    if (mat.empty()) null else ocr.recognise(mat, languages)
                } finally {
                    mat.release()
                }
            }.getOrNull()?.let { text -> "${page.id}-${System.nanoTime()}.words".also { store.file(it).writeText(text) } }
        }
        val now = page(page.id)
        // Solo si la página sigue con la misma imagen, y los idiomas son los mismos
        val same = now?.result == result && now.words == null && settings.languages == languages
        when {
            words != null && same -> {
                pages = pages.map { if (it.id == page.id) it.copy(words = words) else it }
                store.save(pages)
            }
            words != null -> store.delete(words)
            // No language, or Tesseract failed: this image is not tried again
            same -> unreadable = unreadable + result
        }
    }

    /** Reads the text of every page again (after the languages change). */
    fun recogniseAll() {
        val old = pages.mapNotNull { it.words }
        unreadable = emptySet()
        pages = pages.map { it.copy(words = null) }
        store.save(pages)
        store.delete(*old.toTypedArray())
    }

    /** Uses the languages [codes] for the text: the words of every page are read again with them. */
    fun useLanguages(codes: Set<String>) {
        if (codes.isEmpty() || codes == settings.languages) return
        settings.languages(codes)
        recogniseAll()
    }

    /** Downloads [language] and, once it is checked, uses it too. */
    fun download(language: Language) {
        if (language.code in fetching) return
        fetching[language.code] = viewModelScope.launch {
            try {
                if (ocr.download(language)) useLanguages(settings.languages + language.code)
                else message = R.string.download_failed
            } finally {
                fetching.remove(language.code)
            }
        }
    }

    /** Stops the download of [code]; what came of it is deleted. */
    fun cancelDownload(code: String) {
        fetching[code]?.cancel()
    }

    /** Waits until no page is being made; false if one could not be made. */
    suspend fun awaitImages(): Boolean {
        snapshotFlow { busy.isEmpty() }.first { it }
        return pages.isNotEmpty() && pages.all { resultFile(it)?.isFile == true }
    }

    // Espera las imágenes y el texto de todas las páginas, y dice el avance
    private suspend fun awaitTexts(): Boolean {
        if (!awaitImages()) return false
        try {
            snapshotFlow {
                // Lo que falta: páginas que se hacen, o sin texto todavía
                val left = if (!settings.recognise) 0
                else pages.count { it.id in busy || (it.words == null && it.result !in unreadable) }
                left to pages.size
            }.first { (left, all) ->
                // The block above only reads: the progress is written here
                reading = if (left == 0) null else (all - left) to all
                left == 0
            }
        } finally {
            reading = null
        }
        return awaitImages()
    }

    /** The document's name, as the person sees it. */
    val title: String get() = settings.title.ifBlank { defaultTitle() }

    fun rename(name: String) = settings.title(name.trim())

    // «Scan Dec 11, 2026», con la fecha en el idioma del teléfono
    private fun defaultTitle() = getApplication<Application>().getString(
        R.string.default_title, DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date()))

    /** A file name for exports, from the title: what no folder accepts becomes "-". */
    fun baseName(): String = title.replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), "-").trim().take(100)
        .ifBlank { "scan-" + SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.ROOT).format(Date()) }

    /**
     * Writes the document as a PDF to [out], once every page has its image
     * and its text; false if some page could not be made.
     */
    suspend fun writePdf(out: OutputStream): Boolean = awaitTexts() && withContext(work) {
        val ready = pages.map { it to resultFile(it) }
        if (ready.any { it.second?.isFile != true }) return@withContext false
        val longPt = settings.paper.longSideMm * PdfWriter.PT_PER_MM
        PdfWriter(out, title).use { pdf ->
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
        val ok = runCatching { job() }.onFailure { Log.w("Export", it) }.getOrDefault(false)
        exporting = false
        message = if (ok) R.string.export_done else R.string.export_failed
    }

    override fun onCleared() {
        if (finderOnce.isInitialized()) finder.close()
        ocr.close()
    }

    /**
     * A change that can be undone: [message] (a string, or plurals with
     * [count]) says what it was, [before] is the order of the pages before
     * it, and [removed] the pages it deleted.
     */
    class Undo(val message: Int, val count: Int, val before: List<String>, val removed: List<Page>,
               val added: List<String> = emptyList())

}
