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
| [OpenCV](https://opencv.org) for Android (`org.opencv:opencv`) | 4.12.0 | Apache-2.0 | © the OpenCV team and contributors | The treatment of images: the straightening of the page now, and later the finding of its edges and the cleaning |
| [Jetpack Compose](https://developer.android.com/compose) (UI, Foundation, Material 3) | 1.13.0 (Material 3 1.5.0) | Apache-2.0 | © The Android Open Source Project | The window |
| [CameraX](https://developer.android.com/media/camera/camerax) | 1.6.2 | Apache-2.0 | © The Android Open Source Project | The camera preview |
| AndroidX Activity, Lifecycle, and the other AndroidX libraries these need | 1.13.0, 2.11.0… | Apache-2.0 | © The Android Open Source Project | The window's life, the permission request |
| [Kotlin standard library](https://kotlinlang.org) and [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) | 2.4.21; 1.9.0 | Apache-2.0 | © JetBrains s.r.o. and Kotlin contributors | The language of the app |
| [Guava](https://github.com/google/guava) and [Dagger](https://dagger.dev) (brought by CameraX) | 33.3.1; 2.59 | Apache-2.0 | © The Guava Authors; © The Dagger Authors | Used inside CameraX |
| Annotations brought by the libraries above: JSpecify, JetBrains annotations, Checker Framework qualifiers | — | Apache-2.0; MIT (Checker Framework) | © their authors | None at run time |

The Apache License 2.0 and the MIT licence allow their use in a program
under the GPL 3. The full texts of the Apache License and of the GPL are in
[`LICENSES/`](../LICENSES) and inside the APK.

Of OpenCV, the APK keeps only the builds for ARM processors (arm64-v8a and
armeabi-v7a); the debug build adds the one for x86_64, for the emulator.


What it took from other programs
--------------------------------

These are programs by the same author, Nicolas Vaughan, under the GPL 3 or
later.

| Program | What was taken |
|---|---|
| [py-tagger](https://github.com/nivaca/py-tagger) | The build (Gradle, R8, the copy of the signed APK to `dist/` with its OpenPGP signature), the test runner (`tools/test.sh`), the release tools (`tools/release.py`, `tools/zenodo.py`, `tools/store_notes.py`, `tools/check_reproducible.py`), the recipe for F-Droid, the test that checks the Spanish texts, and the shape of the documentation. Code copied and adapted. |
| [py-abbr](https://github.com/nivaca/py-abbr) | `tools/zenodo.py` and its test `tests/test_zenodo.py`, which put each release on Zenodo; py-abbr is where they are kept, and every project takes them from it as they are (here through py-tagger, which adds only the SPDX line). Code copied. |
| [py-record](https://github.com/nivaca/py-record), [py-metronome for Android](https://github.com/nivaca/py-metronome-android) and [py-tuner for Android](https://github.com/nivaca/py-tuner-android) | Through py-tagger, where they came from: the same build and release tools. |


Free scanners that were studied
-------------------------------

Before writing any code, seven free scanners for Android were read, at the
commits given here, to learn how each one captures, finds the page,
straightens and cleans it, recognises its text and writes the PDF. Nothing
was copied from them so far; what was learnt, and what will be taken, is
said in each row. (Stage 1 of [DESCRIPTION.md](DESCRIPTION.md) tells the
study.)

| Project | Author | Licence | What was learnt or taken |
|---|---|---|---|
| [FairScan](https://github.com/pynicolas/FairScan) 2.5.0 (b9065db) | The FairScan authors (maintainer: pynicolas) | GPL-3.0-or-later | The split of the code into an Android app and a module of image treatment in plain Kotlin, tested on the desktop with OpenCV for the JVM (openpnp), and the way its Gradle files declare this: the module compiled against openpnp's OpenCV, the app bringing OpenCV for Android, the Kotlin plugins under the Android Gradle Plugin 9 (read, and the same declarations written here); and a lesson: FairScan leaves Android's cloud backup on, so scans could end up in it, and py-scanner turns it off. Its code was only read. Its segmentation model, [fairscan-segmentation-model](https://github.com/pynicolas/fairscan-segmentation-model) (GPL-3.0, DeepLabV3+ with MobileNetV2), will find the pages, and other parts of its code (fitting the edges from the contour's directions, the real proportions of the page, the binarisation) may be copied later, with credit here. |
| [MakeACopy](https://github.com/egdels/makeacopy) 4.11.0 (76fb112) | egdels (schliweb) | Apache-2.0 | Ideas for later: a PDF written as a stream, the removal of shadows by a map of gains, saving into a synchronised folder. Only read. |
| [OSS Document Scanner](https://github.com/ossappscollective/OSS-DocumentScanner) (b086c48) | Martin Guillon | MIT | Its classic OpenCV detector (edges at several thresholds, candidates scored by their angles) and its automatic capture once the page is still, both to be followed in the fallback detector. Only read. |
| [OpenNoteScanner](https://github.com/allgood/OpenNoteScanner) (15c1788) | Claudemir Todo Bom | GPL-3.0 | The classic detection with Canny and contours, and the size of the straightened page taken from the longer of each pair of opposite sides (its `fourPointTransform`), which `Quad.outputSize` follows. Only read; the rule is written anew here. |
| [CleanSCAN](https://github.com/Ljupch0/CleanSCAN) (6196f21) | Shouvik Basu; its scan library Jhansi Karee | Apache-2.0 | Scoring candidate outlines by convexity, area and angles. Only read. |
| [doc-skanner](https://github.com/mars885/doc-skanner) (ec1ddf0) | Paul Rybitskyi | Apache-2.0 | A corner editor with handles on the corners and the middle of the sides, and a magnifier. Only read. |
| [LiveEdgeDetection](https://github.com/rruffer/LiveEdgeDetection) (a32a3db) | Aditya Arora | Apache-2.0 | Hints to the person holding the phone ("move closer"); evening out the paper's brightness before finding the edges. Only read. |

Three other sources were read for the same work:

| Source | Author | Licence | What was taken |
|---|---|---|---|
| The sample `squares.cpp` of [OpenCV](https://github.com/opencv/opencv/blob/4.x/samples/cpp/squares.cpp) | the OpenCV team | Apache-2.0 | The measure of how far a four-sided outline is from a rectangle: the largest cosine of its angles, which `Quad.maxCosine` computes. CleanSCAN and OSS Document Scanner took it from there. Only read; written anew in Kotlin. |
| *4 Point OpenCV getPerspective Transform Example*, [PyImageSearch](https://pyimagesearch.com/2014/08/25/4-point-opencv-getperspective-transform-example/) (2014) | Adrian Rosebrock | — (a tutorial) | The common form of straightening a page with OpenCV, which OpenNoteScanner and most of the others follow: the four corners mapped to a rectangle as wide and tall as the longer opposite sides. Only read. |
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
| [Python](https://www.python.org) | PSF-2.0 | The tools of the release and their tests |
| [GnuPG](https://gnupg.org) | GPL-3.0-or-later | Signs the APK, `SHA256SUMS` and the tag |
| [gh](https://cli.github.com) | MIT | Makes the releases on GitHub |
| [fdroidserver](https://gitlab.com/fdroid/fdroidserver) | AGPL-3.0-or-later | Makes the own F-Droid repository |
| [Inkscape](https://inkscape.org) | GPL-2.0-or-later | Draws the icon of the stores from its SVG |
