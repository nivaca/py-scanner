// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * El documento en curso: sus páginas, guardadas en la memoria interna de la
 * app (filesDir/document), con la foto original de cada una, su contorno y
 * cómo se limpia. Sobrevive a que Android cierre la app; se borra al
 * empezar un documento nuevo.
 */
package io.github.nivaca.pyscanner

import io.github.nivaca.pyscanner.imageprocessing.Filter
import io.github.nivaca.pyscanner.imageprocessing.Point
import io.github.nivaca.pyscanner.imageprocessing.Quad
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One page: its photo, where the page is in it, and how it is finished. */
data class Page(
    val id: String,
    /** The photo, as a file of the document's folder; [turn] makes it upright. */
    val photo: String,
    val photoWidth: Int,
    val photoHeight: Int,
    /** The page's corners in the photo. */
    val quad: Quad,
    /** Whether [quad] was found (false: the whole photo, to be set by hand). */
    val found: Boolean,
    /** The camera's focal length in pixels of the photo, if known. */
    val focal: Double?,
    val filter: Filter,
    /** Clockwise turn of the finished page, in degrees. */
    val rotation: Int,
    /** The finished page, as a file of the document's folder, once made. */
    val result: String? = null,
    /** The recognised words of [result], as a file, if recognised. */
    val words: String? = null,
    /** When the photo was taken, in milliseconds since 1970 (0: not known). */
    val taken: Long = 0,
    /**
     * Clockwise turn that makes [photo] upright (0, 90, 180 or 270): the
     * camera's JPEG is kept as it came, unturned. [photoWidth],
     * [photoHeight] and [quad] are always those of the upright photo.
     */
    val turn: Int = 0,
)

/** The page without its finished image and words: what they are made from. */
fun Page.unmade() = copy(result = null, words = null)

/** The whole photo, as an outline. */
fun whole(w: Int, h: Int) = Quad(Point(0.0, 0.0), Point(w - 1.0, 0.0), Point(w - 1.0, h - 1.0), Point(0.0, h - 1.0))

class DocumentStore(val dir: File) {

    private val index = File(dir, "document.json")

    fun file(name: String) = File(dir, name)

    fun load(): List<Page> = try {
        val array = JSONArray(index.readText())
        (0 until array.length()).map { page(array.getJSONObject(it)) }
            // Una página cuya foto falta no sirve
            .filter { file(it.photo).isFile }
    } catch (_: Exception) {
        emptyList()
    }

    /** Writes the index; a file written whole and then renamed, never half. */
    fun save(pages: List<Page>) {
        dir.mkdirs()
        val array = JSONArray()
        pages.forEach { array.put(json(it)) }
        val part = File(dir, "document.json.part")
        part.writeText(array.toString())
        part.renameTo(index)
    }

    /**
     * Deletes the files no page uses (left by a page deleted or changed
     * while the app was closed). Only at start, before any work begins:
     * later, a file being made is not yet in any page.
     */
    fun sweep(pages: List<Page>) {
        val used = pages.flatMap { listOfNotNull(it.photo, it.result, it.words) }.toSet() + setOf(index.name)
        dir.listFiles()?.filter { it.name !in used }?.forEach { it.delete() }
    }

    /** Deletes these files of the folder. */
    fun delete(vararg names: String?) = names.filterNotNull().forEach { file(it).delete() }

    private fun json(p: Page) = JSONObject().apply {
        put("id", p.id); put("photo", p.photo); put("width", p.photoWidth); put("height", p.photoHeight)
        put("quad", JSONArray(p.quad.corners.flatMap { listOf(it.x, it.y) }))
        put("found", p.found); p.focal?.let { put("focal", it) }
        put("filter", p.filter.name); put("rotation", p.rotation)
        p.result?.let { put("result", it) }; p.words?.let { put("words", it) }
        put("taken", p.taken); put("turn", p.turn)
    }

    private fun page(o: JSONObject): Page {
        val q = o.getJSONArray("quad")
        val c = (0 until 4).map { Point(q.getDouble(2 * it), q.getDouble(2 * it + 1)) }
        return Page(
            id = o.getString("id"), photo = o.getString("photo"),
            photoWidth = o.getInt("width"), photoHeight = o.getInt("height"),
            quad = Quad(c[0], c[1], c[2], c[3]), found = o.optBoolean("found", true),
            focal = if (o.has("focal")) o.getDouble("focal") else null,
            filter = runCatching { Filter.valueOf(o.getString("filter")) }.getOrDefault(Filter.COLOR),
            rotation = o.optInt("rotation", 0),
            result = o.optString("result").ifEmpty { null }, words = o.optString("words").ifEmpty { null },
            // Las páginas de antes no tenían fecha
            taken = o.optLong("taken", 0),
            // Las fotos de antes se guardaban ya derechas
            turn = o.optInt("turn", 0),
        )
    }
}
