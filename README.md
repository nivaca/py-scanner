py-scanner
==========

An Android app that turns pages into PDF files with the phone's camera: it
finds the page in the picture, straightens it, cleans it up and makes its
text searchable, all on the phone, without sending anything anywhere.

*Leer en español: [README_es.md](README_es.md).*

**State:** in use. The first version, 1.0, came out on 11 December 2026;
the newest one is always on the
[releases page](https://github.com/nivaca/py-scanner/releases). What it does
is below.


What it does
------------

- **Capture.** A live outline of the page over the camera image, steadied
  from frame to frame; the picture taken by itself once the page is still,
  or with the shutter (also the volume keys); zoom with two fingers;
  several pages in one
  document; pictures imported from the gallery.
- **Finding the page.** A small neural network that tells paper from what
  is around it (the segmentation model of FairScan, under the GPL), and the
  classic method of OpenCV (edges and contours) when the network is not
  sure. The four corners can always be moved by hand, with a magnifier.
- **Cleaning up.** The page straightened, with its real proportions;
  shadows and the colour of the light removed; colour, grey, soft grey,
  black and white, and a mode for whiteboards; or only straightened, in
  colour or in grey. Nothing touches the photo: crop, turns and mode are
  settings of the page, and the photo is kept as it came, also when
  imported.
- **Text.** Recognition of the text with Tesseract, on the phone. English
  and Spanish come with the app; the other 121 languages are chosen on the
  panel of text recognition, with their names in the phone's language, and
  downloaded when wanted, each file checked against a known checksum. The text goes into
  the PDF as an invisible layer, so it can be searched and copied. It is
  read in the background, after the page is shown and never while the
  camera is open; the export of the PDF waits for what is left.
- **Output.** Multi-page PDF (black-and-white pages small, with the fax
  compression of CCITT Group 4) or JPEG; shared to other apps, or saved in
  any folder, also one that a synchronising app (Nextcloud, Syncthing)
  watches.
- **Review.** After the photos, the pages one by one, large, slid with the
  finger, zoomed with two fingers or a double tap, and a strip of all of
  them to jump to any; tools to take a page
  again, crop it, turn it, change its filter or delete it; the document's
  name, which the PDF takes; "Export", and "Start over" to begin again
  from nothing.
- **Order.** A page touched and held is dragged to another place, or
  selected; selected pages are deleted together or taken to the start or
  the end. The whole document can be reversed, sorted by the date of the
  photos, or have its fronts and backs put together, for sheets printed on
  both sides. A deletion, or a change of the order, can be undone.

There is no account, no cloud of its own and no limit of pages. Pencil
that is faint in the photo stays faint after the cleaning, and in black
and white photographs printed on a page are only a rough sketch; for such
pages grey, or the original, is better.


Installing
----------

It needs Android 10 or later, and a phone with an ARM processor (as
nearly all are). It uses the camera, and the internet only to download the
data of a language for text recognition, when asked. The signed APK is in
the [releases on GitHub](https://github.com/nivaca/py-scanner/releases)
and in my F-Droid repository (`https://nivaca.codeberg.page/fdroid/repo`);
the source of each version, signed, is also on Zenodo:
[10.5281/zenodo.25104482](https://doi.org/10.5281/zenodo.25104482) (this DOI always leads to the newest
version).


Building
--------

It needs a JDK (17 or newer) and the Android SDK with platform 37.2 (the
newest AndroidX libraries ask to be compiled against it; the app still
targets Android 16, API 36). There is no native code of its own: OpenCV
and LiteRT come ready-made from Maven Central. The build downloads the
model that finds the page (FairScan's, 4.9 MB, from its releases on GitHub)
and the data of English and Spanish for Tesseract (tessdata_fast, 6.4 MB),
and stops if a SHA-256 is not the expected one, so the first build needs
the internet. Tesseract comes built from JitPack (Tesseract4Android).
Write the path of the SDK in `local.properties`
(`sdk.dir=/home/me/Android/Sdk`), or set `ANDROID_HOME`. With a phone connected and USB debugging on, or an emulator running
(`installDebug` installs on every device connected; for one only, build
with `./gradlew assembleDebug` and use `adb -s SERIAL install -r
app/build/outputs/apk/debug/app-debug.apk`):

    ./gradlew installDebug
    adb shell am start -n io.github.nivaca.pyscanner/.MainActivity

The debug build also carries OpenCV, LiteRT and Tesseract for x86_64, so
that it runs in the emulator; the release build carries only the two ARM
versions, and is about 43 MB (5 of them the model, 6 the data of two
languages). `./gradlew assembleRelease -PwithX86` adds x86_64 to the
release build too, to try it in the emulator. `adb logcat -s PageAnalyzer` shows how
long the analysis of a frame takes. One test runs the real model on the
device: `./gradlew connectedDebugAndroidTest`.

The code is in two parts. `app/` is the Android app (Kotlin, Jetpack
Compose, CameraX). `imageprocessing/` is the treatment of images, in plain
Kotlin for the JVM with OpenCV's Java API and nothing of Android, so that
its tests run on the computer, with OpenCV for the desktop. `tools/test.sh`
runs all the tests at once: those of both parts, on the JVM, and those of
the release tools, in Python.


Releases and signing
--------------------

`./gradlew assembleRelease` makes the release APK, shrunk with R8, and copies
it to `dist/py-scanner-VERSION.apk`, replacing the older ones there. It is
signed only if the file `keystore.properties` exists in the root of the
project, with the keys `storeFile`, `storePassword`, `keyAlias` and
`keyPassword`; the key and that file are not in git. Without them, the
release APK comes out unsigned, as on F-Droid's build server.

The copy in `dist/` is also signed with OpenPGP, as
`dist/py-scanner-VERSION.apk.asc`, when gpg has the secret key of the project
(the one of all my programs; its public half is
[GPG-KEY-py-scanner.asc](GPG-KEY-py-scanner.asc)). The variable
`PY_SCANNER_GPG_KEY` names another key; without the key, the build says so
and leaves only the Android signature. To check a release:

    gpg --import GPG-KEY-py-scanner.asc
    gpg --verify py-scanner-VERSION.apk.asc py-scanner-VERSION.apk
    gpg --verify SHA256SUMS.asc SHA256SUMS && sha256sum -c SHA256SUMS
    apksigner verify --print-certs py-scanner-VERSION.apk

The Android certificate's SHA-256 is
`58cb9fd8d6a9b846278db3eab2bdd79c445e3e0d9657c907da498074fbc82b48`.

A new version is published with one command, after writing what is new
under `## Unreleased` in `CHANGELOG.md` and `## Sin publicar` in
`CHANGELOG_es.md`:

    python3 tools/release.py [--version X.Y] [--dry-run] [--yes]

It runs all the tests first, and stops if one fails. It raises `versionCode`
and `versionName` (1.0 to 1.1, unless `--version` says otherwise; the first
time, it releases the version written in `app/build.gradle.kts`), gives
those two sections the version and today's date, puts the version in
`docs/`, and writes the notes for the stores. It commits (`vX.Y`), signs the
tag, and builds the signed APK from the tag, as F-Droid needs; if the build
fails, it undoes the commit and the tag. It writes
`build/release/SHA256SUMS` and its signature `SHA256SUMS.asc`, and checks
every signature, and the tag's, as a user would, with only the public key;
if one fails, nothing is published. Then it pushes `main` and the tag to
`origin` (GitHub), makes the release there with the APK, `SHA256SUMS`, their
`.asc` and the public key, with notes taken from the changelog, puts the APK
in my F-Droid repository, and publishes the source of the tag on Zenodo. It
asks before changing anything, and `--dry-run` only says what it would do.
It needs `gh`, `gpg` with the key of the project, a clean `main` and
`keystore.properties`. If it stops after tagging, running it again publishes
what is missing, and a release that GitHub left as a draft gets its files
and is published. At the end it removes `build/release/` and
`build/zenodo/`, since GitHub and Zenodo have those files; `dist/` keeps
only the APK and its signature.

The native libraries are never stripped of their symbols, on any machine:
Gradle strips them only where it finds its own NDK, so the APK would
otherwise depend on the machine that built it, and F-Droid's build would not
match the published one.


F-Droid
-------

The description, the icon, the notes of each version and, later, the
screenshots for F-Droid are in `fastlane/metadata/android/` (in English
and Spanish). The build recipe for F-Droid's own repository is
`fdroid/io.github.nivaca.pyscanner.yml`: it builds the tag `vVERSION` from
the folder `app`, and finds new versions by their tags.
`tools/check_reproducible.py [VERSION]` checks, as F-Droid would, that the
tag builds again into the APK of the release, apart from the signature.


Documentation
-------------

- How it was made: [docs/DESCRIPTION.md](docs/DESCRIPTION.md) (in Spanish,
  [docs/DESCRIPCIÓN_es.md](docs/DESCRIPCIÓN_es.md)).
- The open-source software it uses, and the free scanners that were studied
  before writing it: [docs/THIRD-PARTY.md](docs/THIRD-PARTY.md).
- The changes of each version: [CHANGELOG.md](CHANGELOG.md).


License
-------

py-scanner is free software: you can redistribute it and/or modify it under
the terms of the GNU General Public License as published by the Free
Software Foundation, either version 3 of the License, or (at your option)
any later version (`GPL-3.0-or-later`; see [LICENSE](LICENSE)).

The APK also carries FairScan's model for finding the page, © Pierre-Yves
Nicolas, under the GPL 3; [OpenCV](https://opencv.org) 4.12.0, © the
OpenCV team and contributors, LiteRT, © Google, Tesseract 5.5.1 and its
data, © Google, built by Tesseract4Android, © Adaptech s.r.o., the AndroidX
libraries (Jetpack Compose, CameraX, Activity, Lifecycle), © Google and the
Android Open Source Project, and the [Kotlin standard
library](https://kotlinlang.org), © JetBrains and contributors, all under
the Apache License 2.0; and, with Tesseract, Leptonica (BSD-2-Clause),
libpng (libpng-2.0) and libjpeg (IJG): this software is based in part on
the work of the Independent JPEG Group. The texts of all these licences are
in [`LICENSES/`](LICENSES), and inside the APK.

Nicolas Vaughan, nicolasvaughan@proton.me
