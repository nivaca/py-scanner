// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Los nombres de los idiomas de Tesseract: con su escritura cuando el
 * código la lleva, en el idioma del teléfono, y nunca con un código
 * desnudo si hay un nombre.
 */
package io.github.nivaca.pyscanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class LanguageNameTest {
    private val english = Locale.ENGLISH
    private val spanish = Locale.forLanguageTag("es")

    @Test
    fun plainLanguages() {
        assertEquals("English", displayName("eng", english))
        assertEquals("Inglés", displayName("eng", spanish))
        assertEquals("Latin", displayName("lat", english))
    }

    @Test
    fun scriptsAreNamed() {
        assertEquals("Chinese (Simplified)", displayName("chi_sim", english))
        assertEquals("Chinese (Traditional)", displayName("chi_tra_vert", english))
        assertEquals("Azerbaijani (Cyrillic)", displayName("aze_cyrl", english))
        assertEquals("Serbian (Latin)", displayName("srp_latn", english))
        val fraktur = displayName("deu_latf", english)
        assertTrue(fraktur, fraktur.startsWith("German") && "Fraktur" in fraktur)
    }

    @Test
    fun variantMarksAreLeftOut() {
        assertEquals("Italian", displayName("ita_old", english))
        assertEquals("Japanese", displayName("jpn_vert", english))
    }

    @Test
    fun noLanguageIsLeftAsACode() {
        // Every code of the table gets a real name, in both languages of the app
        val codes = File(File("..").canonicalFile, "app/src/main/assets/tessdata.tsv").readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }.map { it.substringBefore('\t') }
        assertTrue(codes.size > 100)
        for (locale in listOf(english, spanish)) for (code in codes) {
            val name = displayName(code, locale)
            // (an unknown code comes back as it is; "Lao" is a real name)
            assertTrue("$code in $locale: $name", name != code && !name.contains('_'))
        }
    }
}
