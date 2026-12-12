Open-source software used by py-scanner
=======================================

*(Español: [TERCEROS_es.md](TERCEROS_es.md))*

py-scanner is free software, under the GNU General Public License, version 3
or later (GPL-3.0-or-later). This page lists what the APK carries from
others, what was taken from the author's other programs, the free scanners
that were studied before writing it, and the tools that build, test and
publish it. Licences are given as SPDX identifiers, as each project
declares them.


What the APK carries
--------------------

| Software | Version | Licence | Copyright | What it is for |
|---|---|---|---|---|
| [OpenCV](https://opencv.org) for Android (`org.opencv:opencv`) | 4.12.0 | Apache-2.0 | © the OpenCV team and contributors | The treatment of images: finding the page's outline, straightening it, cleaning it |
| [fairscan-segmentation-model](https://github.com/pynicolas/fairscan-segmentation-model) (`page-model.tflite`), downloaded by the build and checked by its SHA-256 | 1.2.0 | GPL-3.0 | © Pierre-Yves Nicolas (pynicolas), the author of FairScan | The model that tells, for each point of a small copy of the camera's image, whether it is paper: it finds the page. A DeepLabV3+ network with a MobileNetV2 encoder, trained by its author on the [fairscan-segmentation-dataset](https://github.com/pynicolas/fairscan-segmentation-dataset) (whose photos are under CC BY-NC-SA 4.0; only the model, under the GPL, is in the APK) |
| [LiteRT](https://ai.google.dev/edge/litert) (`com.google.ai.edge.litert:litert`) | 1.4.1 | Apache-2.0 | © Google LLC and the TensorFlow authors | Runs the model on the phone |
| [Tesseract4Android](https://github.com/adaptech-cz/Tesseract4Android) (`cz.adaptech.tesseract4android:tesseract4android`, from JitPack) | 4.9.0 | Apache-2.0 | © 2019 Adaptech s.r.o., Robert Pösel | Tesseract and the libraries below, built for Android, with a Java interface |
| [Tesseract OCR](https://github.com/tesseract-ocr/tesseract), inside Tesseract4Android | 5.5.1 | Apache-2.0 | © Google Inc. and the Tesseract contributors | Recognises the text of the pages |
| [Leptonica](http://www.leptonica.org), inside Tesseract4Android | 1.85.0 | BSD-2-Clause | © 2001-2020 Leptonica (Dan Bloomberg) | The images Tesseract works on |
| [libjpeg](https://ijg.org) of the Independent JPEG Group, inside Tesseract4Android | 9f | IJG | © 1991-2024 Thomas G. Lane, Guido Vollbeding | Used by Leptonica. This software is based in part on the work of the Independent JPEG Group |
| [libpng](http://www.libpng.org/pub/png/libpng.html), inside Tesseract4Android | 1.6.48 | libpng-2.0 | © 1995-2025 The PNG Reference Library Authors, and the others named in its licence | Used by Leptonica |
| [tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast) at commit 8741641 (of 1 August 2024, after the tag 4.1.0), the data of English (`eng`) and Spanish (`spa`), downloaded by the build and checked by their SHA-256; the other languages are downloaded by the app when chosen, and checked the same way | — | Apache-2.0 | © Google Inc. | What Tesseract knows of each language |
| `glyphless.ttf`, a font whose glyphs are empty, copied from Tesseract's `src/api/pdf_ttf.h` (5.5.1) into `imageprocessing/src/main/resources/` | — | Apache-2.0 | © Google Inc. | The invisible layer of text in the PDF |
| [Jetpack Compose](https://developer.android.com/compose) (UI, Foundation, Material 3) | 1.13.0 (Material 3 1.5.0) | Apache-2.0 | © The Android Open Source Project | The window |
| [Material icons for Compose](https://developer.android.com/jetpack/androidx/releases/compose-material) (`androidx.compose.material:material-icons-extended`), the icons of Material Design; R8 keeps only those used | 1.7.8 | Apache-2.0 | © The Android Open Source Project; the icons © Google LLC | The icons of the review's tools |
| [CameraX](https://developer.android.com/media/camera/camerax) | 1.6.2 | Apache-2.0 | © The Android Open Source Project | The camera preview, its analysis and the photos |
| [AndroidX ExifInterface](https://developer.android.com/jetpack/androidx/releases/exifinterface) (brought by CameraX, and also named by the app) | 1.4.2 | Apache-2.0 | © The Android Open Source Project | The focal length and the date of the photos imported from the gallery |
| AndroidX Activity, Lifecycle (with ViewModel for Compose), and the other AndroidX libraries these need | 1.13.0, 2.11.0… | Apache-2.0 | © The Android Open Source Project | The window's life, the permission request, the state of the document while the app is open |
| [Kotlin standard library](https://kotlinlang.org) and [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) | 2.4.21; 1.9.0 | Apache-2.0 | © JetBrains s.r.o. and Kotlin contributors | The language of the app |
| [Guava](https://github.com/google/guava) and [Dagger](https://dagger.dev) (brought by CameraX) | 33.3.1; 2.59 | Apache-2.0 | © The Guava Authors; © The Dagger Authors | Used inside CameraX |
| Annotations brought by the libraries above: JSpecify, JetBrains annotations, Checker Framework qualifiers | — | Apache-2.0; MIT (Checker Framework) | © their authors | None at run time |

The Apache License 2.0, the MIT licence and the licences of Leptonica
(BSD-2-Clause), libjpeg (IJG) and libpng (libpng-2.0) allow their use in a
program under the GPL 3. The licences of Leptonica, libjpeg and libpng ask
that their notices go with the binaries; Tesseract4Android carries none of
them, so they are in `LICENSES/` (`BSD-2-Clause-Leptonica.txt`, `IJG.txt`,
`libpng-2.0.txt`), taken from the sources of Tesseract4Android 4.9.0, and
go inside the APK with the full texts of the Apache License and of the GPL.

Of OpenCV, LiteRT and Tesseract, the APK keeps only the builds for ARM
processors (arm64-v8a and armeabi-v7a); the debug build adds the ones for
x86_64, for the emulator, and so does the release build with `-PwithX86`.


What it took from other programs
--------------------------------

These are programs by the same author, Nicolas Vaughan, under the GPL 3 or
later.

| Program | What was taken |
|---|---|
| [py-tagger](https://github.com/nivaca/py-tagger) | The build (Gradle, R8, the copy of the signed APK to `dist/` with its OpenPGP signature), the test runner (`tools/test.sh`), the release tools (`tools/release.py`, `tools/zenodo.py`, `tools/store_notes.py`, `tools/check_reproducible.py`), the recipe for F-Droid, the test that checks the Spanish texts, the shape of the documentation, and the About window with its list of licences (`Licenses.kt`, with the way the texts are made to wrap; the window written anew in Compose). Code copied and adapted. |
| [py-abbr](https://github.com/nivaca/py-abbr) | `tools/zenodo.py` and its test `tests/test_zenodo.py`, which put each release on Zenodo; py-abbr is where they are kept, and every project takes them from it as they are (here through py-tagger, which adds only the SPDX line). Code copied. |
| [py-record](https://github.com/nivaca/py-record), [py-metronome for Android](https://github.com/nivaca/py-metronome-android) and [py-tuner for Android](https://github.com/nivaca/py-tuner-android) | Through py-tagger, where they came from: the same build and release tools. |


Free scanners that were studied
-------------------------------

Before writing any code, seven free scanners for Android were read, at the
commits given here, to learn how each one captures, finds the page,
straightens and cleans it, recognises its text and writes the PDF. What was
learnt and what was copied is said in each row; of them, only one file of
FairScan was copied. (Stage 1 of [DESCRIPTION.md](DESCRIPTION.md) tells the
study.)

| Project | Author | Licence | What was learnt or taken |
|---|---|---|---|
| [FairScan](https://github.com/pynicolas/FairScan) 2.5.0 (b9065db) | The FairScan authors (maintainer: Pierre-Yves Nicolas, pynicolas) | GPL-3.0-or-later | The split of the code into an Android app and a module of image treatment in plain Kotlin, tested on the desktop with OpenCV for the JVM (openpnp), and the way its Gradle files declare this: the module compiled against openpnp's OpenCV, the app bringing OpenCV for Android, the Kotlin plugins under the Android Gradle Plugin 9 (read, and the same declarations written here); and a lesson: FairScan leaves Android's cloud backup on, so scans could end up in it, and py-scanner turns it off. **Copied:** `ContourOrientation.kt` (fitting the four sides of a page to the outline of the model's region by the directions of its stretches, and taking the corners where the sides meet), as `imageprocessing/.../ContourOrientation.kt`, with FairScan's copyright and licence kept at its head; only the package and the point type were changed. **Read and followed, written anew:** the way it runs its model (the input of 256 × 256, the model loaded once and run on two threads, the model downloaded by the build); cutting the model's map at several levels and keeping the best quad (its `DocumentDetection.kt`), here scored in another way; showing an outline only once it has stayed still for three frames, and a jump of 20 pixels as a new page (its `QuadStabilizer`); asking the camera for its focal length to find the real proportions of the page, which FairScan computes by vanishing points and py-scanner by another method (`Proportions`, see Zhang and He below). Its segmentation model is in the first table. |
| [MakeACopy](https://github.com/egdels/makeacopy) 4.11.0 (76fb112) | egdels (schliweb) | Apache-2.0 | The removal of shadows by dividing the page by an estimate of its background, which `Enhance` also does, written anew; saving into a folder that an app of synchronisation watches, which Android's dialog allows. Only read. |
| [OSS Document Scanner](https://github.com/ossappscollective/OSS-DocumentScanner) (b086c48) | Martin Guillon | MIT | Its classic OpenCV detector (edges at several thresholds, candidates scored by their angles), followed in `ClassicDetector`, which also looks for edges in two ways and scores the candidates by their angles and size; and its automatic photo once the page is still, which `AutoShutter` also takes (the rule of waiting until the page leaves before the next photo is py-scanner's own). Only read. |
| [OpenNoteScanner](https://github.com/allgood/OpenNoteScanner) (15c1788) | Claudemir Todo Bom | GPL-3.0 | The classic detection with Canny and contours, and the size of the straightened page taken from the longer of each pair of opposite sides (its `fourPointTransform`), which `Quad.outputSize` follows. Only read; the rule is written anew here. |
| [CleanSCAN](https://github.com/Ljupch0/CleanSCAN) (6196f21) | Shouvik Basu; its scan library Jhansi Karee | Apache-2.0 | Scoring candidate outlines by convexity, area and angles. Only read. |
| [doc-skanner](https://github.com/mars885/doc-skanner) (ec1ddf0) | Paul Rybitskyi | Apache-2.0 | A corner editor with handles on the corners and on the middle of the sides, and a magnifier under the finger, which `CornerEditor` also has, written anew in Compose. Only read. |
| [LiveEdgeDetection](https://github.com/rruffer/LiveEdgeDetection) (a32a3db) | Aditya Arora | Apache-2.0 | Evening out the paper's brightness by dividing it by a smoothed copy, as `Enhance` does; hints to the person holding the phone ("move closer"), not taken. Only read. |

Other sources were read for the same work:

| Source | Author | Licence | What was taken |
|---|---|---|---|
| The sample `squares.cpp` of [OpenCV](https://github.com/opencv/opencv/blob/4.x/samples/cpp/squares.cpp) | the OpenCV team | Apache-2.0 | The measure of how far a four-sided outline is from a rectangle: the largest cosine of its angles, which `Quad.maxCosine` computes. CleanSCAN and OSS Document Scanner took it from there. Only read; written anew in Kotlin. |
| *4 Point OpenCV getPerspective Transform Example*, [PyImageSearch](https://pyimagesearch.com/2014/08/25/4-point-opencv-getperspective-transform-example/) (2014) | Adrian Rosebrock | — (a tutorial) | The common form of straightening a page with OpenCV, which OpenNoteScanner and most of the others follow: the four corners mapped to a rectangle as wide and tall as the longer opposite sides. Only read. |
| Zhengyou Zhang and Li-wei He, "Whiteboard scanning and image enhancement", *Digital Signal Processing* 17 (2007), 414–432 | Zhengyou Zhang, Li-wei He | — (an article) | The real proportions of a page seen in perspective, from its four corners and the focal length (estimated from the corners when the camera does not tell it), which `Proportions` computes. Written from the article. |
| J. Sauvola and M. Pietikäinen, "Adaptive document image binarization", *Pattern Recognition* 33 (2000), 225–236 | Jaakko Sauvola, Matti Pietikäinen | — (an article) | The local threshold of black and white (`Enhance.sauvola`): a point is black if it is darker than a threshold drawn from the mean and the deviation around it. Written from the article's formula. |
| H. Knutsson and C.-F. Westin, "Normalized and differential convolution", *Proceedings of CVPR* (1993), 515–523 | Hans Knutsson, Carl-Fredrik Westin | — (an article) | The idea of the normalised convolution, with which `PaperLight` fills in the light under printed areas from the paper around them: the light is blurred together with a mask of the paper and divided by the blurred mask. Written anew. |
| [fairscan-segmentation-dataset](https://github.com/pynicolas/fairscan-segmentation-dataset) 2.1 | Pierre-Yves Nicolas (pynicolas) | CC BY-NC-SA 4.0 | Its 180 photos of validation served to judge the finding of the page (stage 3), and the 117 of them with their corners marked, to tune the cleaning (stage 16). They were used on the computer only; none is in the project or the APK. |
| Tesseract's PDF output, [`src/api/pdfrenderer.cpp`](https://github.com/tesseract-ocr/tesseract/blob/main/src/api/pdfrenderer.cpp) and `pdf_ttf.h` | Google Inc. and the Tesseract contributors | Apache-2.0 | The form of the invisible text layer: a Type 0 font with empty glyphs (`GlyphLessFont`), each word placed on its box and stretched to its width (`Tz`), drawn in render mode 3. `pdfrenderer.cpp` only read, `PdfWriter` written anew; the font of `pdf_ttf.h` copied (see the first table). |
| The example of dragging in a grid of Compose, [`LazyGridDragAndDropDemo.kt`](https://github.com/androidx/androidx/blob/androidx-main/compose/foundation/foundation/integration-tests/foundation-demos/src/main/java/androidx/compose/foundation/demos/LazyGridDragAndDropDemo.kt), in AndroidX's demos of Compose Foundation | The Android Open Source Project | Apache-2.0 | How to drag an element of a `LazyVerticalGrid`: the gesture caught on the whole grid after a long press, the element under the finger found in the grid's layout, the dragged one drawn with an offset while the others move with `animateItem`, the scroll kept when the first visible element moves, and the scroll near the edges. Only read; the dragging of `PagesScreen` was written anew, and it follows the finger rather than the middle of the page. |
| ITU-T recommendations T.4 and T.6 | the International Telecommunication Union | — (standards) | The fax compression of CCITT Group 4 and its tables of codes, from which `CcittG4` was written. |
| The PDF specification, ISO 32000-1 (PDF 1.7) | the International Organization for Standardization | — (a standard) | The structure that `PdfWriter` writes. |
| F-Droid's build recipe for FairScan, `metadata/org.fairscan.app.yml` in [fdroiddata](https://gitlab.com/fdroid/fdroiddata) | the F-Droid contributors | AGPL-3.0-or-later | The knowledge that F-Droid builds OpenCV 4.12.0, LiteRT and Tesseract4Android as they are, which decided the version of OpenCV. Only read. |

One lesson came from all of them together: those that order the corners
of a page by quadrant, or by x + y and y − x, mix them up when the page is
turned by about 45°. py-scanner orders them by their angle around the
centre (`Quad.of`), and its tests turn a page from 0° to 85°.


Tools that build and test it
----------------------------

| Software | Licence | What for |
|---|---|---|
| [Gradle](https://gradle.org) and its wrapper (`gradle/wrapper/`, in the source) | Apache-2.0 | Builds the app |
| [Android Gradle Plugin](https://developer.android.com/build) and the Android SDK (build-tools, platform 37.2) | Apache-2.0 (the SDK under the Android Software Development Kit License) | Builds, shrinks (R8), signs and checks the APK |
| [Kotlin compiler](https://kotlinlang.org) and its Compose plugin | Apache-2.0 | Compiles the app |
| [OpenCV for the JVM](https://github.com/openpnp/opencv) 4.9.0-0, packaged by OpenPnP | BSD-3-Clause (the packaging; OpenCV 4.9 itself is Apache-2.0) | The tests of the image treatment run with it on the computer; it is not in the APK |
| [JUnit](https://junit.org/junit4/) 4.13.2 | EPL-1.0 | The tests of the Kotlin code |
| The JDK's reader of TIFF images (`javax.imageio`, OpenJDK) | GPL-2.0 with the Classpath exception | Decodes the fax compression in its test; not in the APK |
| [qpdf](https://qpdf.sourceforge.io), [Poppler](https://poppler.freedesktop.org)'s `pdfinfo`, `pdfimages` and `pdftotext`, and [MuPDF](https://mupdf.com)'s `mutool` | Apache-2.0; GPL-2.0-or-later; AGPL-3.0-or-later | Checking the PDFs by hand: their structure, their images, their text, how they look |
| [AndroidX Test](https://developer.android.com/training/testing) (runner 1.7.0, ext.junit 1.3.0) | Apache-2.0 | The test that runs the real model on a phone or the emulator; not in the APK |
| [Python](https://www.python.org) | PSF-2.0 | The tools of the release and their tests |
| [GnuPG](https://gnupg.org) | GPL-3.0-or-later | Signs the APK, `SHA256SUMS` and the tag |
| [gh](https://cli.github.com) | MIT | Makes the releases on GitHub |
| [fdroidserver](https://gitlab.com/fdroid/fdroidserver) | AGPL-3.0-or-later | Makes the own F-Droid repository |
| [Inkscape](https://inkscape.org) | GPL-2.0-or-later | Draws the icon of the stores from its SVG |
