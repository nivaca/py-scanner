// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Lo que lleva el APK de otros, con su versión, sus autores y su licencia,
 * para la ventana «Acerca de» (Licencias), con el texto entero de cada
 * licencia, que va en los assets (LICENSES/ del código). docs/THIRD-PARTY.md
 * dice lo mismo y para qué sirve cada cosa; una prueba comprueba que las
 * dos listas y los textos no se separen. La forma viene de py-tagger.
 */
package io.github.nivaca.pyscanner

/**
 * A piece of software that the APK carries: its name and version, who holds
 * its copyright, its licence as an SPDX expression, the files of LICENSES/
 * with the full texts, and its address.
 */
data class Component(
    val name: String,
    val version: String,
    val holder: String,
    val license: String,
    val files: List<String>,
    val url: String,
)

object Licenses {
    // Los textos de LICENSES/
    private const val GPL = "GPL-3.0-or-later.txt"
    private const val APACHE = "Apache-2.0.txt"
    private const val AOSP = "© The Android Open Source Project"

    // En el orden de docs/THIRD-PARTY.md, con py-scanner primero
    val components = listOf(
        Component("py-scanner", "", "© 2026 Nicolas Vaughan", "GPL-3.0-or-later", listOf(GPL), "https://github.com/nivaca/py-scanner"),
        Component("OpenCV", "4.12.0", "© the OpenCV team and contributors", "Apache-2.0", listOf(APACHE), "https://opencv.org"),
        Component("fairscan-segmentation-model", "1.2.0", "© Pierre-Yves Nicolas", "GPL-3.0", listOf(GPL),
            "https://github.com/pynicolas/fairscan-segmentation-model"),
        Component("LiteRT", "1.4.1", "© Google LLC and the TensorFlow authors", "Apache-2.0", listOf(APACHE), "https://ai.google.dev/edge/litert"),
        Component("Tesseract4Android", "4.9.0", "© 2019 Adaptech s.r.o., Robert Pösel", "Apache-2.0", listOf(APACHE),
            "https://github.com/adaptech-cz/Tesseract4Android"),
        Component("Tesseract OCR", "5.5.1", "© Google Inc. and the Tesseract contributors", "Apache-2.0", listOf(APACHE),
            "https://github.com/tesseract-ocr/tesseract"),
        Component("Leptonica", "1.85.0", "© 2001-2020 Leptonica (Dan Bloomberg)", "BSD-2-Clause", listOf("BSD-2-Clause-Leptonica.txt"),
            "http://www.leptonica.org"),
        Component("libjpeg", "9f", "© 1991-2024 Thomas G. Lane, Guido Vollbeding", "IJG", listOf("IJG.txt"), "https://ijg.org"),
        Component("libpng", "1.6.48", "© 1995-2025 The PNG Reference Library Authors", "libpng-2.0", listOf("libpng-2.0.txt"),
            "http://www.libpng.org/pub/png/libpng.html"),
        Component("tessdata_fast", "8741641", "© Google Inc.", "Apache-2.0", listOf(APACHE), "https://github.com/tesseract-ocr/tessdata_fast"),
        Component("Jetpack Compose", "1.13.0", AOSP, "Apache-2.0", listOf(APACHE), "https://developer.android.com/compose"),
        Component("Material icons for Compose", "1.7.8", "$AOSP; the icons © Google LLC", "Apache-2.0", listOf(APACHE),
            "https://developer.android.com/jetpack/androidx/releases/compose-material"),
        Component("CameraX", "1.6.2", AOSP, "Apache-2.0", listOf(APACHE), "https://developer.android.com/media/camera/camerax"),
        Component("AndroidX ExifInterface", "1.4.2", AOSP, "Apache-2.0", listOf(APACHE),
            "https://developer.android.com/jetpack/androidx/releases/exifinterface"),
        Component("AndroidX Activity, Lifecycle", "1.13.0, 2.11.0", AOSP, "Apache-2.0", listOf(APACHE), "https://developer.android.com/jetpack/androidx"),
        Component("Kotlin standard library", "2.4.21", "© JetBrains s.r.o. and Kotlin contributors", "Apache-2.0", listOf(APACHE), "https://kotlinlang.org"),
        Component("kotlinx.coroutines", "1.9.0", "© JetBrains s.r.o. and Kotlin contributors", "Apache-2.0", listOf(APACHE),
            "https://github.com/Kotlin/kotlinx.coroutines"),
        Component("Guava", "33.3.1", "© The Guava Authors", "Apache-2.0", listOf(APACHE), "https://github.com/google/guava"),
        Component("Dagger", "2.59", "© The Dagger Authors", "Apache-2.0", listOf(APACHE), "https://dagger.dev"),
    )

    /**
     * [text] for a narrow screen: the lines of each paragraph joined, so that
     * it wraps to the width (the texts break their lines at about 72
     * characters); paragraphs, and the lines of a heading or a list, stay apart.
     */
    fun reflow(text: String): String =
        text.replace("\r\n", "\n").split(Regex("\n[ \t]*\n")).joinToString("\n\n") { paragraph ->
            val lines = paragraph.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val out = StringBuilder()
            var afterHeading = false
            for (line in lines) {
                // Un título corto en mayúsculas va en su renglón, y también una línea que empieza un punto
                val heading = line.length < 60 && line == line.uppercase() && line.any { it.isLetter() }
                val item = Regex("^([0-9]+\\.|\\([a-z0-9]+\\)|[-*•])\\s").containsMatchIn(line)
                if (out.isNotEmpty()) out.append(if (heading || item || afterHeading) "\n" else " ")
                out.append(line)
                afterHeading = heading
            }
            out.toString()
        }
}
