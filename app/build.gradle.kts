// SPDX-License-Identifier: GPL-3.0-or-later
import java.net.URI
import java.security.MessageDigest
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// La clave de firma está fuera de git, en keystore.properties (véase el
// README).  Sin ese archivo, como en el servidor de F-Droid, que firma con
// su propia clave, la versión release sale sin firmar.
val keystoreFile = rootProject.file("keystore.properties")
val keystore = Properties().apply {
    if (keystoreFile.isFile) keystoreFile.inputStream().use { load(it) }
}

// El modelo que encuentra la página: el de FairScan (GPL-3.0-or-later, de
// Pierre-Yves Nicolas, autor de FairScan), que se baja al
// compilar, como hace FairScan y acepta F-Droid, en lugar de guardar en git
// un binario de 5 MB. A diferencia de FairScan, aquí se comprueba su suma
// SHA-256: el APK lleva siempre el mismo modelo.
abstract class DownloadModel : DefaultTask() {
    @get:org.gradle.api.tasks.Input abstract val fileName: Property<String>
    @get:org.gradle.api.tasks.Input abstract val url: Property<String>
    @get:org.gradle.api.tasks.Input abstract val sha256: Property<String>
    @get:org.gradle.api.tasks.OutputDirectory abstract val outputDirectory: DirectoryProperty

    @org.gradle.api.tasks.TaskAction
    fun download() {
        val file = outputDirectory.file(fileName).get().asFile
        fun sum(f: File) = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
        // Already there and right: nothing to do (also offline)
        if (file.isFile && sum(file) == sha256.get()) return
        file.parentFile.mkdirs()
        val part = File(file.path + ".part")
        URI(url.get()).toURL().openStream().use { input -> part.outputStream().use { input.copyTo(it) } }
        val got = sum(part)
        if (got != sha256.get()) {
            part.delete()
            throw GradleException("The model's SHA-256 is $got, not ${sha256.get()}")
        }
        part.renameTo(file)
    }
}

val downloadModel = tasks.register<DownloadModel>("downloadModel") {
    // fairscan-segmentation-model 1.2.0: DeepLabV3+ con MobileNetV2, 256 × 256
    fileName = "page-model.tflite"
    url = "https://github.com/pynicolas/fairscan-segmentation-model/releases/download/v1.2.0/fairscan-segmentation-model.tflite"
    sha256 = "96e14d7e610dd0c27b768b228fbc553b4ec119ebe68f3a3594029a25400691d2"
    outputDirectory = layout.buildDirectory.dir("model")
}

// Los datos de Tesseract para inglés y español, que van en el APK: los
// «fast» de tessdata_fast (Apache-2.0), del mismo commit que la tabla de
// assets/tessdata.tsv, comprobados igual que el modelo
val tessdataCommit = "87416418657359cb625c412a48b6e1d6d41c29bd"
val downloadTessdata = listOf(
    "eng" to "7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2",
    "spa" to "6f2e04d02774a18f01bed44b1111f2cd7f3ba7ac9dc4373cd3f898a40ea6b464",
).map { (code, sum) ->
    tasks.register<DownloadModel>("downloadTessdata-$code") {
        fileName = "tessdata/$code.traineddata"
        url = "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/$tessdataCommit/$code.traineddata"
        sha256 = sum
        outputDirectory = layout.buildDirectory.dir("tessdata-$code")
    }
}

android {
    namespace = "io.github.nivaca.pyscanner"
    // Compose y Activity 1.13 piden compilar con la API 37.1 o más nueva;
    // targetSdk sigue en 36, como en mis otras apps.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.nivaca.pyscanner"
        minSdk = 29
        targetSdk = 36
        versionCode = 5
        versionName = "1.4"
        // Instrumented tests (app/src/androidTest), run with connectedDebugAndroidTest
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Solo los procesadores ARM de los teléfonos. OpenCV trae también
        // x86 y x86_64, con las rutinas IPP de Intel (56 MB solo la de
        // x86_64): van solo en la versión debug, para el emulador.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            // -PwithX86: también x86_64, para probar la versión release en el emulador
            if (providers.gradleProperty("withX86").isPresent) abiFilters += "x86_64"
        }
    }

    signingConfigs {
        if (keystoreFile.isFile) {
            create("release") {
                storeFile = rootProject.file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // El emulador de este ordenador es x86_64
            ndk { abiFilters += "x86_64" }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    // F-Droid pide no incluir este bloque, que va cifrado con una clave de Google.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // Native libraries compressed inside the APK (Android unpacks them on
    // installing): the download is about half as big.
    // LiteRT maps the model straight from the APK, so it must not be compressed
    androidResources {
        noCompress += "tflite"
        // Los datos de Tesseract tampoco: se copian, y ya vienen comprimidos
        noCompress += "traineddata"
    }

    packaging {
        jniLibs.useLegacyPackaging = true
        // Nunca se quitan los símbolos de las bibliotecas nativas: Gradle
        // solo lo hace si encuentra su NDK, así que en otra máquina (la de
        // F-Droid) el APK saldría distinto y dejaría de ser reproducible.
        jniLibs.keepDebugSymbols += "**/*.so"
    }

    testOptions {
        unitTests.all {
            it.maxParallelForks = Runtime.getRuntime().availableProcessors()
        }
    }
}

dependencies {
    // El tratamiento de imágenes, que se prueba en la JVM
    implementation(project(":imageprocessing"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    // Los iconos de la barra de herramientas (R8 deja solo los usados)
    implementation(libs.androidx.compose.material.icons)

    // The camera: preview, analysis of frames, and the photo itself
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    // La fecha y la focal de las fotos importadas (ya venía con CameraX)
    implementation(libs.androidx.exifinterface)
    // Ya venía con AndroidX; se declara porque la app lo usa (SharedPreferences.edit, createBitmap)
    implementation(libs.androidx.core.ktx)

    // OpenCV for Android (Java API and native library), the one that
    // :imageprocessing is compiled against
    implementation(libs.opencv.android)

    // Runs the model that finds the page
    implementation(libs.litert)

    // Recognises the text (Tesseract and Leptonica, built for Android)
    implementation(libs.tesseract4android)

    testImplementation(libs.junit)
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}

// Los textos de las licencias (LICENSES/) van también dentro del APK, como sus assets: la GPL y la licencia
// Apache piden que viajen con el programa compilado.
androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addStaticSourceDirectory(rootProject.file("LICENSES").path)
        // y el modelo, bajado y comprobado antes
        variant.sources.assets?.addGeneratedSourceDirectory(downloadModel, DownloadModel::outputDirectory)
        downloadTessdata.forEach { variant.sources.assets?.addGeneratedSourceDirectory(it, DownloadModel::outputDirectory) }
    }
}

// Al final de cada versión release firmada, el APK se copia también a
// dist/ como py-scanner-VERSIÓN.apk, en lugar de los anteriores, para que
// dist/ tenga siempre el más nuevo.  Sin firma (como en F-Droid) no se copia
// nada.
//
// Además, si gpg tiene la clave secreta del proyecto, el APK de dist/ lleva
// una firma OpenPGP aparte (.apk.asc), como los paquetes de mis programas. La
// clave es SIGNING_KEY, o la que diga la variable PY_SCANNER_GPG_KEY; gpg pide
// su contraseña (o la toma de gpg-agent, si la recuerda).  Sin la clave, el
// APK queda solo con su firma de Android.

// The project's OpenPGP key (Nicolas Vaughan, ed25519, 2026), the same as
// in my other programs (packaging/build-rpm.sh); its public half is GPG-KEY-py-scanner.asc.
val SIGNING_KEY = "81870643CA221AF90C30554EBE6832CD35994948"

val distApk = tasks.register("distApk") {
    // Todo lo que viene del proyecto se lee aquí, al configurar: con la
    // caché de configuración, la tarea no puede tocar el proyecto al correr
    val version = android.defaultConfig.versionName
    val apkFile = layout.buildDirectory.file("outputs/apk/release/app-release.apk")
    val dist = rootProject.file("dist")
    val root = rootProject.projectDir.path
    val signingKey = SIGNING_KEY
    doLast {
        // Runs a command and gives its exit code and output
        fun run(vararg command: String): Pair<Int, String> {
            val p = ProcessBuilder(*command).redirectErrorStream(true).start()
            val out = p.inputStream.bufferedReader().readText()
            return p.waitFor() to out
        }
        val apk = apkFile.get().asFile
        if (!apk.isFile) return@doLast
        dist.mkdirs()
        dist.listFiles { f ->
            f.name.startsWith("py-scanner-") && (f.name.endsWith(".apk") || f.name.endsWith(".apk.asc"))
        }?.forEach { it.delete() }
        val out = File(dist, "py-scanner-$version.apk")
        apk.copyTo(out, overwrite = true)
        println("dist/${out.name}")

        // F-Droid compila la etiqueta vVERSIÓN y compara su APK con este
        // (compilación reproducible); el APK guarda el commit del que sale,
        // así que solo coincide si se compiló desde la etiqueta, sin cambios.
        val tag = "v$version"
        val head = try { run("git", "-C", root, "rev-parse", "HEAD").second.trim() } catch (_: java.io.IOException) { "" }
        val tagged = try { run("git", "-C", root, "rev-parse", "--verify", "-q", "$tag^{commit}") } catch (_: java.io.IOException) { 1 to "" }
        val dirty = try { run("git", "-C", root, "status", "--porcelain", "--untracked-files=no").second.isNotBlank() } catch (_: java.io.IOException) { false }
        when {
            tagged.first != 0 ->
                println("Note: there is no tag $tag yet; F-Droid will compare its build of $tag with the APK of that release.")
            tagged.second.trim() != head || dirty ->
                println("WARNING: this APK is not built from the tag $tag" +
                        (if (dirty) " (the work tree has changes)" else "") +
                        ", so it will not match F-Droid's build. For the release, build from $tag.")
            else -> println("Built from the tag $tag.")
        }

        val key = System.getenv("PY_SCANNER_GPG_KEY")?.takeIf { it.isNotBlank() } ?: signingKey
        val hasKey = try {
            run("gpg", "--batch", "--list-secret-keys", key).first == 0
        } catch (_: java.io.IOException) {
            false                                  // no gpg at all
        }
        if (!hasKey) {
            println("Not signed with OpenPGP: gpg has no secret key $key")
            return@doLast
        }
        val (code, text) = run("gpg", "--batch", "--yes", "--armor", "--local-user", key,
                                "--detach-sign", out.path)
        if (code != 0) throw GradleException("gpg could not sign ${out.name}:\n$text")
        val (ok, check) = run("gpg", "--batch", "--verify", out.path + ".asc", out.path)
        if (ok != 0) throw GradleException("the signature of ${out.name} does not verify:\n$check")
        println("dist/${out.name}.asc")
    }
}
tasks.matching { it.name == "assembleRelease" }.configureEach { finalizedBy(distApk) }
