// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * El reconocimiento del texto, con Tesseract (Tesseract4Android). Los
 * datos de inglés y de español van en el APK; los de otros idiomas se bajan
 * cuando se piden, de tessdata_fast en GitHub, a un commit fijo, y se
 * comprueba la suma SHA-256 de cada uno con la tabla de assets/tessdata.tsv
 * antes de usarlo. Es lo único para lo que la app usa internet.
 */
package io.github.nivaca.pyscanner

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.graphics.createBitmap
import com.googlecode.tesseract.android.TessBaseAPI
import io.github.nivaca.pyscanner.imageprocessing.Word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest

/** A language that can be recognised: its Tesseract code, and its file's size and SHA-256. */
data class Language(val code: String, val size: Long, val sha256: String)

class Ocr(private val context: Context) : AutoCloseable {

    // Tesseract quiere la carpeta que contiene «tessdata»
    private val root = File(context.filesDir, "ocr")
    private val tessdata = File(root, "tessdata")

    /** Every language that can be downloaded, from the table in the assets. */
    val available: List<Language> by lazy {
        context.assets.open("tessdata.tsv").bufferedReader().readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { it.split('\t') }.map { Language(it[0], it[1].toLong(), it[2]) }
    }

    /** Languages being downloaded now, with their progress (0 to 1). */
    var downloads by mutableStateOf(mapOf<String, Float>())
        private set

    private var api: TessBaseAPI? = null
    private var loaded: String? = null

    // Grows when a language comes or goes, so that the window looks again
    private var files by mutableIntStateOf(0)

    /** Whether the data of [code] is on the phone. */
    // (leer files ata la ventana a los cambios; nunca es negativo)
    fun installed(code: String) = files >= 0 && (File(tessdata, "$code.traineddata").isFile || code in BUNDLED)

    /**
     * The words of [page] (1 or 3 channels), one a line as
     * "left top right bottom text" separated by tabs; or null if no
     * language is there.
     */
    @Synchronized
    fun recognise(page: Mat, languages: Set<String>): String? {
        val codes = languages.filter { installed(it) }.sorted()
        if (codes.isEmpty()) return null
        val tess = engine(codes.joinToString("+")) ?: return null
        val rgba = Mat()
        Imgproc.cvtColor(page, rgba, if (page.channels() == 1) Imgproc.COLOR_GRAY2RGBA else Imgproc.COLOR_BGR2RGBA)
        val bitmap = createBitmap(rgba.width(), rgba.height())
        Utils.matToBitmap(rgba, bitmap)
        rgba.release()
        tess.setImage(bitmap)
        // Run the recognition, then walk its words
        tess.utF8Text
        val out = StringBuilder()
        tess.resultIterator?.let { words ->
            words.begin()
            do {
                val text = words.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_WORD)?.trim()
                val box = words.getBoundingRect(TessBaseAPI.PageIteratorLevel.RIL_WORD)
                if (!text.isNullOrEmpty() && box != null) {
                    out.append("${box.left}\t${box.top}\t${box.right}\t${box.bottom}\t${text.replace('\t', ' ')}\n")
                }
            } while (words.next(TessBaseAPI.PageIteratorLevel.RIL_WORD))
            words.delete()
        }
        tess.clear()
        bitmap.recycle()
        return out.toString()
    }

    // Tesseract, cargado con estos idiomas; se reutiliza mientras no cambien
    private fun engine(languages: String): TessBaseAPI? {
        if (loaded == languages) return api
        api?.recycle()
        api = null; loaded = null
        copyBundled()
        val tess = TessBaseAPI()
        return if (tess.init(root.path, languages, TessBaseAPI.OEM_LSTM_ONLY)) {
            tess.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
            api = tess; loaded = languages; tess
        } else {
            tess.recycle(); null
        }
    }

    // Los datos del APK, copiados una vez a la carpeta de Tesseract
    private fun copyBundled() {
        tessdata.mkdirs()
        for (code in BUNDLED) {
            val file = File(tessdata, "$code.traineddata")
            if (file.isFile) continue
            val part = File(file.path + ".part")
            context.assets.open("tessdata/$code.traineddata").use { input -> part.outputStream().use { input.copyTo(it) } }
            part.renameTo(file)
        }
    }

    /** Downloads [language] and checks it; true if it is then on the phone. */
    suspend fun download(language: Language): Boolean = withContext(Dispatchers.IO) {
        val file = File(tessdata, "${language.code}.traineddata")
        if (file.isFile) return@withContext true
        tessdata.mkdirs()
        val part = File(file.path + ".part")
        withContext(Dispatchers.Main) { downloads = downloads + (language.code to 0f) }
        try {
            val connection = URI("$BASE/${language.code}.traineddata").toURL().openConnection() as HttpURLConnection
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            val digest = MessageDigest.getInstance("SHA-256")
            var done = 0L
            connection.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        // Detenida desde la ventana: se deja aquí
                        ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        digest.update(buffer, 0, n)
                        done += n
                        val progress = (done.toFloat() / language.size).coerceAtMost(1f)
                        withContext(Dispatchers.Main) { downloads = downloads + (language.code to progress) }
                    }
                }
            }
            // Solo se acepta el archivo de la tabla, byte a byte
            val sum = digest.digest().joinToString("") { "%02x".format(it) }
            if (done != language.size || sum != language.sha256) {
                part.delete()
                false
            } else part.renameTo(file)
        } catch (e: CancellationException) {
            part.delete()
            throw e
        } catch (_: Exception) {
            part.delete()
            false
        } finally {
            // (también si se detuvo: por eso NonCancellable)
            withContext(NonCancellable + Dispatchers.Main) { downloads = downloads - language.code; files++ }
        }
    }

    /** Deletes a downloaded language (those of the APK stay). */
    @Synchronized
    fun remove(code: String) {
        if (code in BUNDLED) return
        // Tesseract may hold it open: let it go first
        api?.recycle(); api = null; loaded = null
        File(tessdata, "$code.traineddata").delete()
        files++
    }

    @Synchronized
    override fun close() {
        api?.recycle(); api = null; loaded = null
    }

    companion object {
        /** The languages whose data the APK carries. */
        val BUNDLED = setOf("eng", "spa")

        // tessdata_fast, en el mismo commit que la tabla de sumas
        private const val BASE = "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/87416418657359cb625c412a48b6e1d6d41c29bd"

        /** The words saved by [recognise]. */
        fun parse(text: String): List<Word> = text.lineSequence().mapNotNull { line ->
            val f = line.split('\t', limit = 5)
            if (f.size < 5) null
            else runCatching { Word(f[4], f[0].toInt(), f[1].toInt(), f[2].toInt(), f[3].toInt()) }.getOrNull()
        }.toList()
    }
}
