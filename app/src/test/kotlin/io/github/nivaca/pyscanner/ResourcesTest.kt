// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Lo que debe ir de la mano: cada texto de la ventana en inglés y en
 * español, con las mismas partes (%1$s...), los textos de las licencias
 * en LICENSES/, que van en el APK, y la lista de la ventana «Acerca de»,
 * que debe decir lo mismo que docs/THIRD-PARTY.md y docs/TERCEROS_es.md.
 */
package io.github.nivaca.pyscanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ResourcesTest {
    // (las pruebas corren en app/; LICENSES/ está un nivel más arriba)
    private val root = File("..").canonicalFile

    private fun read(path: String) = File(root, "app/src/main/res/$path").readText()

    /** {name: text} of the translatable strings of a strings.xml. */
    private fun strings(path: String): Map<String, String> =
        Regex("""<string name="([a-z0-9_]+)"([^>]*)>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(read(path))
            .filterNot { "translatable=\"false\"" in it.groupValues[2] }
            .associate { it.groupValues[1] to it.groupValues[3] }

    // The placeholders of a text, sorted: %1$s, %2$d, %1$.1f...
    private fun placeholders(text: String) = Regex("""%\d+\$(\.\d+)?[sdf]""").findAll(text).map { it.value }.sorted().toList()

    /** {name: placeholders of every quantity} of the plurals of a strings.xml. */
    private fun plurals(path: String): Map<String, Set<String>> =
        Regex("""<plurals name="([a-z0-9_]+)">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(read(path))
            .associate { it.groupValues[1] to placeholders(it.groupValues[2]).toSet() }

    @Test
    fun everyTextIsInSpanish() {
        val en = strings("values/strings.xml")
        val es = strings("values-es/strings.xml")
        assertTrue("no strings found", en.isNotEmpty())
        assertEquals("the same names", en.keys.sorted(), es.keys.sorted())
        // Each translation keeps the same placeholders
        for ((name, text) in en) {
            assertEquals(name, placeholders(text), placeholders(es.getValue(name)))
        }
    }

    @Test
    fun everyPluralIsInSpanish() {
        // Las formas con número (1 página, 2 páginas), con los mismos marcadores
        val en = plurals("values/strings.xml")
        assertTrue("no plurals found", en.isNotEmpty())
        assertEquals(en, plurals("values-es/strings.xml"))
    }

    @Test
    fun noUnescapedApostrophes() {
        // Android rejects a bare ' in a string; it must be \'
        for (path in listOf("values/strings.xml", "values-es/strings.xml")) {
            for ((name, text) in strings(path)) {
                assertTrue("$path: $name", !Regex("""(?<!\\)'""").containsMatchIn(text))
            }
        }
    }

    @Test
    fun theLicencesTravelWithTheApk() {
        // La GPL del programa, la licencia Apache de las bibliotecas, y las de
        // Leptonica, libjpeg y libpng, que van en el código de Tesseract
        for (name in listOf("GPL-3.0-or-later.txt", "Apache-2.0.txt", "BSD-2-Clause-Leptonica.txt", "IJG.txt", "libpng-2.0.txt")) {
            assertTrue(name, File(root, "LICENSES/$name").length() > 1000)
        }
    }

    @Test
    fun theAboutListMatchesTheDocuments() {
        val thirdParty = File(root, "docs/THIRD-PARTY.md").readText()
        val terceros = File(root, "docs/TERCEROS_es.md").readText()
        for (c in Licenses.components) {
            // Cada texto de licencia, en LICENSES/
            for (f in c.files) assertTrue("${c.name}: $f", File(root, "LICENSES/$f").isFile)
            if (c.name == "py-scanner") continue
            // El nombre en la lista en inglés, y la dirección en las dos
            assertTrue(c.name, c.name.split(", ").all { it in thirdParty })
            assertTrue(c.url, c.url in thirdParty && c.url in terceros)
            // And the version, where there is one
            if (c.version.isNotEmpty()) for (v in c.version.split(", ")) assertTrue("${c.name} $v", v in thirdParty && v in terceros)
        }
    }
}
