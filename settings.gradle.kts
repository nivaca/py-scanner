// SPDX-License-Identifier: GPL-3.0-or-later
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Tesseract4Android se publica en JitPack; de allí, solo eso
        maven("https://jitpack.io") {
            content { includeGroup("cz.adaptech.tesseract4android") }
        }
    }
}
rootProject.name = "py-scanner"
// La app, y el tratamiento de imágenes aparte: Kotlin para la JVM, sin
// Android, para que sus pruebas corran en el ordenador.
include(":app")
include(":imageprocessing")
