// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Los ajustes, en las SharedPreferences de la app; también el nombre del
 * documento en curso.
 */
package io.github.nivaca.pyscanner

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.nivaca.pyscanner.imageprocessing.Filter

/** The size of paper the PDF's pages take. */
enum class Paper(val longSideMm: Double) { A4(297.0), LETTER(279.4) }

class Settings(context: Context) {

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    // Cada ajuste es también estado de Compose, para que la ventana lo siga
    var autoCapture by mutableStateOf(prefs.getBoolean("auto", true))
        private set
    var filter by mutableStateOf(enumOr(prefs.getString("filter", null), Filter.COLOR))
        private set
    var paper by mutableStateOf(enumOr(prefs.getString("paper", null), Paper.A4))
        private set
    var recognise by mutableStateOf(prefs.getBoolean("ocr", true))
        private set
    var languages by mutableStateOf(prefs.getStringSet("languages", null)?.toSet() ?: setOf("eng", "spa"))
        private set
    /** The name of the document in course ("": not given yet). */
    var title by mutableStateOf(prefs.getString("title", "") ?: "")
        private set

    fun autoCapture(on: Boolean) { autoCapture = on; prefs.edit().putBoolean("auto", on).apply() }
    fun filter(f: Filter) { filter = f; prefs.edit().putString("filter", f.name).apply() }
    fun paper(p: Paper) { paper = p; prefs.edit().putString("paper", p.name).apply() }
    fun recognise(on: Boolean) { recognise = on; prefs.edit().putBoolean("ocr", on).apply() }
    fun languages(codes: Set<String>) { languages = codes; prefs.edit().putStringSet("languages", codes).apply() }
    fun title(name: String) { title = name; prefs.edit().putString("title", name).apply() }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        runCatching { enumValueOf<E>(name!!) }.getOrDefault(default)
}
