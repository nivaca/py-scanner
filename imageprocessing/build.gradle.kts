// SPDX-License-Identifier: GPL-3.0-or-later
// El tratamiento de imágenes: Kotlin para la JVM, sin nada de Android, para
// que sus pruebas corran en el ordenador, sin teléfono ni emulador.
// The idea, and the shape of these declarations, come from FairScan
// (GPL-3.0-or-later, github.com/pynicolas/FairScan), whose build was read.
plugins {
    id("java-library")
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    // Only the Java API of OpenCV, at compile time: the app brings its own
    // OpenCV for Android, and the tests the desktop one.
    compileOnly(libs.opencv.jvm)
    testImplementation(libs.opencv.jvm)
    testImplementation(libs.junit)
}

tasks.test {
    // Una JVM por procesador; las clases de prueba se reparten entre ellas
    maxParallelForks = Runtime.getRuntime().availableProcessors()
    // (OpenCV carga su biblioteca nativa: que Java no lo tome por un abuso)
    jvmArgs("--enable-native-access=ALL-UNNAMED")
}
