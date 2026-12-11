Software libre que usa py-scanner
=================================

*(English: [THIRD-PARTY.md](THIRD-PARTY.md))*

py-scanner es software libre, bajo la Licencia Pública General de GNU,
versión 3 o posterior (GPL-3.0-or-later). Esta página dice qué lleva el APK
de otros, qué se tomó de los demás programas del autor, qué escáneres
libres se estudiaron antes de escribirlo y con qué herramientas se compila,
se prueba y se publica. Las licencias van con su identificador SPDX, tal
como las declara cada proyecto.


Lo que lleva el APK
-------------------

| Software | Versión | Licencia | Copyright | Para qué |
|---|---|---|---|---|
| [OpenCV](https://opencv.org) para Android (`org.opencv:opencv`) | 4.12.0 | Apache-2.0 | © el equipo de OpenCV y colaboradores | El tratamiento de las imágenes: encontrar el contorno de la página, enderezarla y, más adelante, limpiarla |
| [fairscan-segmentation-model](https://github.com/pynicolas/fairscan-segmentation-model) (`page-model.tflite`), que baja la compilación y comprueba por su SHA-256 | 1.2.0 | GPL-3.0 | © Pierre-Yves Nicolas (pynicolas), autor de FairScan | El modelo que dice, de cada punto de una copia pequeña de la imagen de la cámara, si es papel: encuentra la página. Una red DeepLabV3+ con codificador MobileNetV2, entrenada por su autor con el [fairscan-segmentation-dataset](https://github.com/pynicolas/fairscan-segmentation-dataset) (cuyas fotos están bajo CC BY-NC-SA 4.0; en el APK va solo el modelo, bajo la GPL) |
| [LiteRT](https://ai.google.dev/edge/litert) (`com.google.ai.edge.litert:litert`) | 1.4.1 | Apache-2.0 | © Google LLC y los autores de TensorFlow | Corre el modelo en el teléfono |
| [Jetpack Compose](https://developer.android.com/compose) (UI, Foundation, Material 3) | 1.13.0 (Material 3 1.5.0) | Apache-2.0 | © The Android Open Source Project | La ventana |
| [CameraX](https://developer.android.com/media/camera/camerax) | 1.6.2 | Apache-2.0 | © The Android Open Source Project | La vista de la cámara |
| AndroidX Activity, Lifecycle y las demás bibliotecas de AndroidX que estas necesitan | 1.13.0, 2.11.0… | Apache-2.0 | © The Android Open Source Project | La vida de la ventana, la petición del permiso |
| [Biblioteca estándar de Kotlin](https://kotlinlang.org) y [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) | 2.4.21; 1.9.0 | Apache-2.0 | © JetBrains s.r.o. y los colaboradores de Kotlin | El lenguaje de la app |
| [Guava](https://github.com/google/guava) y [Dagger](https://dagger.dev) (los trae CameraX) | 33.3.1; 2.59 | Apache-2.0 | © The Guava Authors; © The Dagger Authors | Dentro de CameraX |
| Anotaciones que traen las bibliotecas anteriores: JSpecify, las anotaciones de JetBrains, los calificadores de Checker Framework | — | Apache-2.0; MIT (Checker Framework) | © sus autores | Ninguno mientras la app corre |

La licencia Apache 2.0 y la MIT permiten usarlas en un programa bajo la
GPL 3. Los textos completos de la licencia Apache y de la GPL están en
[`LICENSES/`](../LICENSES) y dentro del APK.

De OpenCV y de LiteRT, el APK guarda solo las compilaciones para
procesadores ARM (arm64-v8a y armeabi-v7a); la versión debug añade las de
x86_64, para el emulador.


Lo que tomó de otros programas
------------------------------

Son programas del mismo autor, Nicolas Vaughan, bajo la GPL 3 o posterior.

| Programa | Lo que se tomó |
|---|---|
| [py-tagger](https://github.com/nivaca/py-tagger) | La compilación (Gradle, R8, la copia del APK firmado en `dist/` con su firma OpenPGP), el lanzador de las pruebas (`tools/test.sh`), las herramientas de publicación (`tools/release.py`, `tools/zenodo.py`, `tools/store_notes.py`, `tools/check_reproducible.py`), la receta de F-Droid, la prueba que revisa los textos en español y la forma de la documentación. Código copiado y adaptado. |
| [py-abbr](https://github.com/nivaca/py-abbr) | `tools/zenodo.py` y su prueba `tests/test_zenodo.py`, que llevan cada versión a Zenodo; py-abbr es donde se guardan, y cada proyecto los toma de allí tal cual (aquí por medio de py-tagger, que solo les añade la línea SPDX). Código copiado. |
| [py-record](https://github.com/nivaca/py-record), [py-metronome para Android](https://github.com/nivaca/py-metronome-android) y [py-tuner para Android](https://github.com/nivaca/py-tuner-android) | Por medio de py-tagger, que lo tomó de ellos: las mismas herramientas de compilación y de publicación. |


Escáneres libres que se estudiaron
----------------------------------

Antes de escribir código se leyeron siete escáneres libres para Android, en
los commits que se indican, para ver cómo cada uno captura, encuentra la
página, la endereza y la limpia, reconoce su texto y escribe el PDF. En
cada fila se dice qué se aprendió, qué se copió y qué se tomará; hasta
ahora solo se copió un archivo de FairScan. (El «Análisis» de
[DESCRIPCIÓN_es.md](DESCRIPCIÓN_es.md) cuenta el estudio.)

| Proyecto | Autor | Licencia | Lo que se aprendió o se tomará |
|---|---|---|---|
| [FairScan](https://github.com/pynicolas/FairScan) 2.5.0 (b9065db) | The FairScan authors (mantenedor: Pierre-Yves Nicolas, pynicolas) | GPL-3.0-or-later | La división del código en una app de Android y un módulo de tratamiento de imágenes en Kotlin llano, probado en el ordenador con el OpenCV para la JVM (openpnp), y la forma en que sus archivos de Gradle lo declaran: el módulo compilado con el OpenCV de openpnp, la app con el OpenCV para Android, los plugins de Kotlin bajo el Android Gradle Plugin 9 (leídos, y escritas aquí las mismas declaraciones); y una lección: FairScan deja activa la copia de seguridad de Android en la nube, donde podrían ir a parar los documentos, y py-scanner la desactiva. **Copiado:** `ContourOrientation.kt` (el ajuste de los cuatro lados de la página al contorno de la región del modelo según la dirección de sus tramos, con las esquinas donde los lados se cortan), como `imageprocessing/.../ContourOrientation.kt`, con el copyright y la licencia de FairScan a la cabeza; solo cambian el paquete y el tipo de punto. **Leído y seguido, escrito de nuevo:** la forma de correr su modelo (la entrada de 256 × 256, el modelo cargado una vez y corrido en dos hilos, bajado por la compilación); cortar el mapa del modelo en varios niveles y quedarse con el mejor contorno (su `DocumentDetection.kt`), aquí puntuado de otro modo; mostrar un contorno solo cuando lleva tres cuadros quieto, y tomar un salto de 20 píxeles por una página nueva (su `QuadStabilizer`). Su modelo de segmentación está en la primera tabla. Otras partes (las proporciones reales de la página, la binarización) podrán copiarse más adelante, con su crédito aquí. |
| [MakeACopy](https://github.com/egdels/makeacopy) 4.11.0 (76fb112) | egdels (schliweb) | Apache-2.0 | Ideas para más adelante: un PDF escrito por partes, la eliminación de sombras con un mapa de ganancias, el guardado en una carpeta sincronizada. Solo leído. |
| [OSS Document Scanner](https://github.com/ossappscollective/OSS-DocumentScanner) (b086c48) | Martin Guillon | MIT | Su detector clásico con OpenCV (bordes con varios umbrales, candidatos puntuados por sus ángulos), que sigue `ClassicDetector`, que también busca los bordes de dos maneras y puntúa los candidatos por sus ángulos y su tamaño; y su captura automática cuando la página está quieta, para más adelante. Solo leído. |
| [OpenNoteScanner](https://github.com/allgood/OpenNoteScanner) (15c1788) | Claudemir Todo Bom | GPL-3.0 | La detección clásica con Canny y contornos, y el tamaño de la página enderezada según el lado más largo de cada par de lados opuestos (su `fourPointTransform`), que sigue `Quad.outputSize`. Solo leído; la regla se escribió de nuevo aquí. |
| [CleanSCAN](https://github.com/Ljupch0/CleanSCAN) (6196f21) | Shouvik Basu; su biblioteca de escaneo, Jhansi Karee | Apache-2.0 | La puntuación de los contornos candidatos por convexidad, área y ángulos. Solo leído. |
| [doc-skanner](https://github.com/mars885/doc-skanner) (ec1ddf0) | Paul Rybitskyi | Apache-2.0 | Un editor de esquinas con asas en las esquinas y en el medio de los lados, y una lupa. Solo leído. |
| [LiveEdgeDetection](https://github.com/rruffer/LiveEdgeDetection) (a32a3db) | Aditya Arora | Apache-2.0 | Indicaciones a quien sostiene el teléfono («acérquese»); igualar el brillo del papel antes de buscar los bordes. Solo leído. |

Para el mismo trabajo se leyeron otras tres fuentes:

| Fuente | Autor | Licencia | Lo que se tomó |
|---|---|---|---|
| El ejemplo `squares.cpp` de [OpenCV](https://github.com/opencv/opencv/blob/4.x/samples/cpp/squares.cpp) | el equipo de OpenCV | Apache-2.0 | La medida de cuánto se aleja un contorno de cuatro lados de un rectángulo: el mayor coseno de sus ángulos, que calcula `Quad.maxCosine`. CleanSCAN y OSS Document Scanner la tomaron de allí. Solo leído; escrito de nuevo en Kotlin. |
| *4 Point OpenCV getPerspective Transform Example*, [PyImageSearch](https://pyimagesearch.com/2014/08/25/4-point-opencv-getperspective-transform-example/) (2014) | Adrian Rosebrock | — (un tutorial) | La forma habitual de enderezar una página con OpenCV, que siguen OpenNoteScanner y casi todos los demás: las cuatro esquinas llevadas a un rectángulo tan ancho y alto como los lados opuestos más largos. Solo leído. |
| La receta de F-Droid para FairScan, `metadata/org.fairscan.app.yml` en [fdroiddata](https://gitlab.com/fdroid/fdroiddata) | los colaboradores de F-Droid | AGPL-3.0-or-later | Saber que F-Droid compila tal cual OpenCV 4.12.0, LiteRT y Tesseract4Android, lo que decidió la versión de OpenCV. Solo leído. |

De todos juntos salió una lección: los que ordenan las esquinas de la
página por cuadrantes, o por x + y e y − x, las confunden cuando la página
está girada unos 45°. py-scanner las ordena por su ángulo alrededor del
centro (`Quad.of`), y sus pruebas giran una página de 0° a 85°.


Herramientas para compilarlo y probarlo
---------------------------------------

| Software | Licencia | Para qué |
|---|---|---|
| [Gradle](https://gradle.org) y su envoltorio (`gradle/wrapper/`, en el código) | Apache-2.0 | Compila la app |
| [Android Gradle Plugin](https://developer.android.com/build) y el SDK de Android (build-tools, plataforma 37.2) | Apache-2.0 (el SDK, bajo la Android Software Development Kit License) | Compila, reduce (R8), firma y comprueba el APK |
| [Compilador de Kotlin](https://kotlinlang.org) y su plugin de Compose | Apache-2.0 | Compila la app |
| [OpenCV para la JVM](https://github.com/openpnp/opencv) 4.9.0-0, empaquetado por OpenPnP | BSD-3-Clause (el empaquetado; OpenCV 4.9 es Apache-2.0) | Con él corren en el ordenador las pruebas del tratamiento de imágenes; no va en el APK |
| [JUnit](https://junit.org/junit4/) 4.13.2 | EPL-1.0 | Las pruebas del código en Kotlin |
| [AndroidX Test](https://developer.android.com/training/testing) (runner 1.7.0, ext.junit 1.3.0) | Apache-2.0 | La prueba que corre el modelo de verdad en un teléfono o el emulador; no va en el APK |
| [Python](https://www.python.org) | PSF-2.0 | Las herramientas de publicación y sus pruebas |
| [GnuPG](https://gnupg.org) | GPL-3.0-or-later | Firma el APK, `SHA256SUMS` y la etiqueta |
| [gh](https://cli.github.com) | MIT | Crea las versiones en GitHub |
| [fdroidserver](https://gitlab.com/fdroid/fdroidserver) | AGPL-3.0-or-later | Hace el repositorio de F-Droid propio |
| [Inkscape](https://inkscape.org) | GPL-2.0-or-later | Dibuja el icono de las tiendas a partir de su SVG |
