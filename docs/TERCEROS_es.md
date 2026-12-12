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
| [OpenCV](https://opencv.org) para Android (`org.opencv:opencv`) | 4.12.0 | Apache-2.0 | © el equipo de OpenCV y colaboradores | El tratamiento de las imágenes: encontrar el contorno de la página, enderezarla, limpiarla |
| [fairscan-segmentation-model](https://github.com/pynicolas/fairscan-segmentation-model) (`page-model.tflite`), que baja la compilación y comprueba por su SHA-256 | 1.2.0 | GPL-3.0 | © Pierre-Yves Nicolas (pynicolas), autor de FairScan | El modelo que dice, de cada punto de una copia pequeña de la imagen de la cámara, si es papel: encuentra la página. Una red DeepLabV3+ con codificador MobileNetV2, entrenada por su autor con el [fairscan-segmentation-dataset](https://github.com/pynicolas/fairscan-segmentation-dataset) (cuyas fotos están bajo CC BY-NC-SA 4.0; en el APK va solo el modelo, bajo la GPL) |
| [LiteRT](https://ai.google.dev/edge/litert) (`com.google.ai.edge.litert:litert`) | 1.4.1 | Apache-2.0 | © Google LLC y los autores de TensorFlow | Corre el modelo en el teléfono |
| [Tesseract4Android](https://github.com/adaptech-cz/Tesseract4Android) (`cz.adaptech.tesseract4android:tesseract4android`, de JitPack) | 4.9.0 | Apache-2.0 | © 2019 Adaptech s.r.o., Robert Pösel | Tesseract y las bibliotecas de abajo, compilados para Android, con una interfaz en Java |
| [Tesseract OCR](https://github.com/tesseract-ocr/tesseract), dentro de Tesseract4Android | 5.5.1 | Apache-2.0 | © Google Inc. y los colaboradores de Tesseract | Reconoce el texto de las páginas |
| [Leptonica](http://www.leptonica.org), dentro de Tesseract4Android | 1.85.0 | BSD-2-Clause | © 2001-2020 Leptonica (Dan Bloomberg) | Las imágenes con las que trabaja Tesseract |
| [libjpeg](https://ijg.org) del Independent JPEG Group, dentro de Tesseract4Android | 9f | IJG | © 1991-2024 Thomas G. Lane, Guido Vollbeding | La usa Leptonica. Este software se basa en parte en el trabajo del Independent JPEG Group («this software is based in part on the work of the Independent JPEG Group») |
| [libpng](http://www.libpng.org/pub/png/libpng.html), dentro de Tesseract4Android | 1.6.48 | libpng-2.0 | © 1995-2025 The PNG Reference Library Authors, y los demás que nombra su licencia | La usa Leptonica |
| [tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast) en el commit 8741641 (del 1 de agosto de 2024, posterior a la etiqueta 4.1.0), los datos del inglés (`eng`) y del español (`spa`), que baja la compilación y comprueba por su SHA-256; los demás idiomas los baja la app cuando se eligen, y los comprueba igual | — | Apache-2.0 | © Google Inc. | Lo que Tesseract sabe de cada idioma |
| `glyphless.ttf`, una fuente de glifos vacíos, copiada de `src/api/pdf_ttf.h` de Tesseract (5.5.1) en `imageprocessing/src/main/resources/` | — | Apache-2.0 | © Google Inc. | La capa invisible de texto del PDF |
| [Jetpack Compose](https://developer.android.com/compose) (UI, Foundation, Material 3) | 1.13.0 (Material 3 1.5.0) | Apache-2.0 | © The Android Open Source Project | La ventana |
| [Iconos de Material para Compose](https://developer.android.com/jetpack/androidx/releases/compose-material) (`androidx.compose.material:material-icons-extended`), los iconos de Material Design; R8 deja solo los usados | 1.7.8 | Apache-2.0 | © The Android Open Source Project; los iconos © Google LLC | Los iconos de las herramientas de la revisión |
| [CameraX](https://developer.android.com/media/camera/camerax) | 1.6.2 | Apache-2.0 | © The Android Open Source Project | La vista de la cámara, su análisis y las fotos |
| [AndroidX ExifInterface](https://developer.android.com/jetpack/androidx/releases/exifinterface) (la trae CameraX, y la app también la nombra) | 1.4.2 | Apache-2.0 | © The Android Open Source Project | La distancia focal y la fecha de las fotos importadas de la galería |
| AndroidX Activity, Lifecycle (con ViewModel para Compose) y las demás bibliotecas de AndroidX que estas necesitan | 1.13.0, 2.11.0… | Apache-2.0 | © The Android Open Source Project | La vida de la ventana, la petición del permiso, el estado del documento mientras la app está abierta |
| [Biblioteca estándar de Kotlin](https://kotlinlang.org) y [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) | 2.4.21; 1.9.0 | Apache-2.0 | © JetBrains s.r.o. y los colaboradores de Kotlin | El lenguaje de la app |
| [Guava](https://github.com/google/guava) y [Dagger](https://dagger.dev) (los trae CameraX) | 33.3.1; 2.59 | Apache-2.0 | © The Guava Authors; © The Dagger Authors | Dentro de CameraX |
| Anotaciones que traen las bibliotecas anteriores: JSpecify, las anotaciones de JetBrains, los calificadores de Checker Framework | — | Apache-2.0; MIT (Checker Framework) | © sus autores | Ninguno mientras la app corre |

La licencia Apache 2.0, la MIT y las de Leptonica (BSD-2-Clause), libjpeg
(IJG) y libpng (libpng-2.0) permiten usarlas en un programa bajo la GPL 3.
Las de Leptonica, libjpeg y libpng piden que sus avisos acompañen a los
binarios; Tesseract4Android no trae ninguno, así que están en `LICENSES/`
(`BSD-2-Clause-Leptonica.txt`, `IJG.txt`, `libpng-2.0.txt`), tomados de las
fuentes de Tesseract4Android 4.9.0, y van dentro del APK con los textos
completos de la licencia Apache y de la GPL.

De OpenCV, LiteRT y Tesseract, el APK guarda solo las compilaciones para
procesadores ARM (arm64-v8a y armeabi-v7a); la versión debug añade las de
x86_64, para el emulador, y también la release con `-PwithX86`.


Lo que tomó de otros programas
------------------------------

Son programas del mismo autor, Nicolas Vaughan, bajo la GPL 3 o posterior.

| Programa | Lo que se tomó |
|---|---|
| [py-tagger](https://github.com/nivaca/py-tagger) | La compilación (Gradle, R8, la copia del APK firmado en `dist/` con su firma OpenPGP), el lanzador de las pruebas (`tools/test.sh`), las herramientas de publicación (`tools/release.py`, `tools/zenodo.py`, `tools/store_notes.py`, `tools/check_reproducible.py`), la receta de F-Droid, la prueba que revisa los textos en español la forma de la documentación, y la ventana «Acerca de» con su lista de licencias (`Licenses.kt`, con la manera de ajustar los textos al ancho; la ventana, escrita de nuevo en Compose). Código copiado y adaptado. |
| [py-abbr](https://github.com/nivaca/py-abbr) | `tools/zenodo.py` y su prueba `tests/test_zenodo.py`, que llevan cada versión a Zenodo; py-abbr es donde se guardan, y cada proyecto los toma de allí tal cual (aquí por medio de py-tagger, que solo les añade la línea SPDX). Código copiado. |
| [py-record](https://github.com/nivaca/py-record), [py-metronome para Android](https://github.com/nivaca/py-metronome-android) y [py-tuner para Android](https://github.com/nivaca/py-tuner-android) | Por medio de py-tagger, que lo tomó de ellos: las mismas herramientas de compilación y de publicación. |


Escáneres libres que se estudiaron
----------------------------------

Antes de escribir código se leyeron siete escáneres libres para Android, en
los commits que se indican, para ver cómo cada uno captura, encuentra la
página, la endereza y la limpia, reconoce su texto y escribe el PDF. En
cada fila se dice qué se aprendió y qué se copió; de ellos solo se copió un
archivo de FairScan. (El «Análisis» de
[DESCRIPCIÓN_es.md](DESCRIPCIÓN_es.md) cuenta el estudio.)

| Proyecto | Autor | Licencia | Lo que se aprendió o se tomó |
|---|---|---|---|
| [FairScan](https://github.com/pynicolas/FairScan) 2.5.0 (b9065db) | The FairScan authors (mantenedor: Pierre-Yves Nicolas, pynicolas) | GPL-3.0-or-later | La división del código en una app de Android y un módulo de tratamiento de imágenes en Kotlin llano, probado en el ordenador con el OpenCV para la JVM (openpnp), y la forma en que sus archivos de Gradle lo declaran: el módulo compilado con el OpenCV de openpnp, la app con el OpenCV para Android, los plugins de Kotlin bajo el Android Gradle Plugin 9 (leídos, y escritas aquí las mismas declaraciones); y una lección: FairScan deja activa la copia de seguridad de Android en la nube, donde podrían ir a parar los documentos, y py-scanner la desactiva. **Copiado:** `ContourOrientation.kt` (el ajuste de los cuatro lados de la página al contorno de la región del modelo según la dirección de sus tramos, con las esquinas donde los lados se cortan), como `imageprocessing/.../ContourOrientation.kt`, con el copyright y la licencia de FairScan a la cabeza; solo cambian el paquete y el tipo de punto. **Leído y seguido, escrito de nuevo:** la forma de correr su modelo (la entrada de 256 × 256, el modelo cargado una vez y corrido en dos hilos, bajado por la compilación); cortar el mapa del modelo en varios niveles y quedarse con el mejor contorno (su `DocumentDetection.kt`), aquí puntuado de otro modo; mostrar un contorno solo cuando lleva tres cuadros quieto, y tomar un salto de 20 píxeles por una página nueva (su `QuadStabilizer`); pedir a la cámara su distancia focal para hallar las proporciones reales de la página, que FairScan calcula por puntos de fuga y py-scanner por otro método (`Proportions`; véase Zhang y He abajo). Su modelo de segmentación está en la primera tabla. |
| [MakeACopy](https://github.com/egdels/makeacopy) 4.11.0 (76fb112) | egdels (schliweb) | Apache-2.0 | La eliminación de sombras dividiendo la página por una estimación de su fondo, que `Enhance` también hace, escrita de nuevo; el guardado en una carpeta que vigila una app de sincronización, que el diálogo de Android permite. Solo leído. |
| [OSS Document Scanner](https://github.com/ossappscollective/OSS-DocumentScanner) (b086c48) | Martin Guillon | MIT | Su detector clásico con OpenCV (bordes con varios umbrales, candidatos puntuados por sus ángulos), que sigue `ClassicDetector`, que también busca los bordes de dos maneras y puntúa los candidatos por sus ángulos y su tamaño; y su foto automática cuando la página está quieta, que también toma `AutoShutter` (la regla de esperar a que la página se vaya antes de la foto siguiente es propia de py-scanner). Solo leído. |
| [OpenNoteScanner](https://github.com/allgood/OpenNoteScanner) (15c1788) | Claudemir Todo Bom | GPL-3.0 | La detección clásica con Canny y contornos, y el tamaño de la página enderezada según el lado más largo de cada par de lados opuestos (su `fourPointTransform`), que sigue `Quad.outputSize`. Solo leído; la regla se escribió de nuevo aquí. |
| [CleanSCAN](https://github.com/Ljupch0/CleanSCAN) (6196f21) | Shouvik Basu; su biblioteca de escaneo, Jhansi Karee | Apache-2.0 | La puntuación de los contornos candidatos por convexidad, área y ángulos. Solo leído. |
| [doc-skanner](https://github.com/mars885/doc-skanner) (ec1ddf0) | Paul Rybitskyi | Apache-2.0 | Un editor de esquinas con asas en las esquinas y en el medio de los lados, y una lupa bajo el dedo, que también tiene `CornerEditor`, escrito de nuevo en Compose. Solo leído. |
| [LiveEdgeDetection](https://github.com/rruffer/LiveEdgeDetection) (a32a3db) | Aditya Arora | Apache-2.0 | Igualar el brillo del papel dividiéndolo por una copia suavizada, como hace `Enhance`; las indicaciones a quien sostiene el teléfono («acérquese»), no tomadas. Solo leído. |

Para el mismo trabajo se leyeron otras fuentes:

| Fuente | Autor | Licencia | Lo que se tomó |
|---|---|---|---|
| El ejemplo `squares.cpp` de [OpenCV](https://github.com/opencv/opencv/blob/4.x/samples/cpp/squares.cpp) | el equipo de OpenCV | Apache-2.0 | La medida de cuánto se aleja un contorno de cuatro lados de un rectángulo: el mayor coseno de sus ángulos, que calcula `Quad.maxCosine`. CleanSCAN y OSS Document Scanner la tomaron de allí. Solo leído; escrito de nuevo en Kotlin. |
| *4 Point OpenCV getPerspective Transform Example*, [PyImageSearch](https://pyimagesearch.com/2014/08/25/4-point-opencv-getperspective-transform-example/) (2014) | Adrian Rosebrock | — (un tutorial) | La forma habitual de enderezar una página con OpenCV, que siguen OpenNoteScanner y casi todos los demás: las cuatro esquinas llevadas a un rectángulo tan ancho y alto como los lados opuestos más largos. Solo leído. |
| Zhengyou Zhang y Li-wei He, «Whiteboard scanning and image enhancement», *Digital Signal Processing* 17 (2007), 414–432 | Zhengyou Zhang, Li-wei He | — (un artículo) | Las proporciones reales de una página vista en perspectiva, a partir de sus cuatro esquinas y la distancia focal (estimada con las esquinas cuando la cámara no la da), que calcula `Proportions`. Escrito a partir del artículo. |
| J. Sauvola y M. Pietikäinen, «Adaptive document image binarization», *Pattern Recognition* 33 (2000), 225–236 | Jaakko Sauvola, Matti Pietikäinen | — (un artículo) | El umbral local del blanco y negro (`Enhance.sauvola`): un punto es negro si es más oscuro que un umbral sacado de la media y la desviación a su alrededor. Escrito a partir de la fórmula del artículo. |
| H. Knutsson y C.-F. Westin, «Normalized and differential convolution», *Proceedings of CVPR* (1993), 515–523 | Hans Knutsson, Carl-Fredrik Westin | — (un artículo) | La idea de la convolución normalizada, con la que `PaperLight` rellena la luz bajo las zonas impresas a partir del papel de alrededor: la luz se difumina junto con una máscara del papel y se divide por la máscara difuminada. Escrito de nuevo. |
| [fairscan-segmentation-dataset](https://github.com/pynicolas/fairscan-segmentation-dataset) 2.1 | Pierre-Yves Nicolas (pynicolas) | CC BY-NC-SA 4.0 | Sus 180 fotos de validación sirvieron para juzgar cómo se encuentra la página (etapa 3), y las 117 que tienen marcadas sus esquinas, para ajustar la limpieza (etapa 16). Se usaron solo en el ordenador; ninguna está en el proyecto ni en el APK. |
| La salida en PDF de Tesseract, [`src/api/pdfrenderer.cpp`](https://github.com/tesseract-ocr/tesseract/blob/main/src/api/pdfrenderer.cpp) y `pdf_ttf.h` | Google Inc. y los colaboradores de Tesseract | Apache-2.0 | La forma de la capa invisible de texto: una fuente Type 0 de glifos vacíos (`GlyphLessFont`), cada palabra puesta en su caja y estirada a su ancho (`Tz`), dibujada en el modo 3. `pdfrenderer.cpp` solo se leyó y `PdfWriter` se escribió de nuevo; la fuente de `pdf_ttf.h` se copió (véase la primera tabla). |
| El ejemplo de arrastre en una cuadrícula de Compose, [`LazyGridDragAndDropDemo.kt`](https://github.com/androidx/androidx/blob/androidx-main/compose/foundation/foundation/integration-tests/foundation-demos/src/main/java/androidx/compose/foundation/demos/LazyGridDragAndDropDemo.kt), en las demostraciones de Compose Foundation de AndroidX | The Android Open Source Project | Apache-2.0 | Cómo arrastrar un elemento de una `LazyVerticalGrid`: el gesto atrapado en toda la cuadrícula tras una pulsación larga, el elemento bajo el dedo hallado en la disposición de la cuadrícula, el arrastrado dibujado con un desplazamiento mientras los demás se mueven con `animateItem`, el desplazamiento conservado cuando se mueve el primer elemento visible, y el desplazamiento cerca de los bordes. Solo leído; el arrastre de `PagesScreen` se escribió de nuevo, y sigue al dedo y no al centro de la página. |
| Las recomendaciones T.4 y T.6 de la UIT-T | la Unión Internacional de Telecomunicaciones | — (normas) | La compresión de fax del grupo 4 del CCITT y sus tablas de códigos, con las que se escribió `CcittG4`. |
| La especificación de PDF, ISO 32000-1 (PDF 1.7) | la Organización Internacional de Normalización | — (una norma) | La estructura que escribe `PdfWriter`. |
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
| El lector de imágenes TIFF del JDK (`javax.imageio`, OpenJDK) | GPL-2.0 con la excepción de Classpath | Decodifica la compresión de fax en su prueba; no va en el APK |
| [qpdf](https://qpdf.sourceforge.io), `pdfinfo`, `pdfimages` y `pdftotext` de [Poppler](https://poppler.freedesktop.org), y `mutool` de [MuPDF](https://mupdf.com) | Apache-2.0; GPL-2.0-or-later; AGPL-3.0-or-later | La revisión a mano de los PDF: su estructura, sus imágenes, su texto, su aspecto |
| [AndroidX Test](https://developer.android.com/training/testing) (runner 1.7.0, ext.junit 1.3.0) | Apache-2.0 | La prueba que corre el modelo de verdad en un teléfono o el emulador; no va en el APK |
| [Python](https://www.python.org) | PSF-2.0 | Las herramientas de publicación y sus pruebas |
| [GnuPG](https://gnupg.org) | GPL-3.0-or-later | Firma el APK, `SHA256SUMS` y la etiqueta |
| [gh](https://cli.github.com) | MIT | Crea las versiones en GitHub |
| [fdroidserver](https://gitlab.com/fdroid/fdroidserver) | AGPL-3.0-or-later | Hace el repositorio de F-Droid propio |
| [Inkscape](https://inkscape.org) | GPL-2.0-or-later | Dibuja el icono de las tiendas a partir de su SVG |
