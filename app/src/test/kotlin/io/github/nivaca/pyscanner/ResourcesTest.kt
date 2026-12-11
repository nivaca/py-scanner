// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Lo que debe ir de la mano: cada texto de la ventana en inglés y en
 * español, con las mismas partes (%1$s...), y los textos de las licencias
 * en LICENSES/, que van en el APK.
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

    // The placeholders of a text, sorted: %1$s, %2$d...
    private fun placeholders(text: String) = Regex("""%\d+\$[sd]""").findAll(text).map { it.value }.sorted().toList()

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
        // El GPL del programa y la licencia Apache de las bibliotecas
        for (name in listOf("GPL-3.0-or-later.txt", "Apache-2.0.txt")) {
            assertTrue(name, File(root, "LICENSES/$name").length() > 1000)
        }
    }
}
