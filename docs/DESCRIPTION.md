How py-scanner was made
=======================

py-scanner is an Android app that turns paper into PDF files with the
phone's camera: it finds the page in the picture, straightens it, cleans it
up and makes its text searchable, all on the phone. Nicolas Vaughan began it
in December 2026. It has no desktop program behind it; it was built in the
same way as my other Android apps, and it took its build and release tools
from py-tagger. It is still being made, and the current one is 1.0. Here I
explain how it was made, in three stages so far.

py-scanner is free software, under the GNU General Public License, version
3 or later. It carries OpenCV, the AndroidX libraries (Jetpack Compose,
CameraX and those they need) and the Kotlin standard library, all under the
Apache License 2.0. `docs/THIRD-PARTY.md` lists them, with the free
scanners that were studied before writing it and the tools that build and
test it.

Nicolas Vaughan is Associate Professor of Literature at the School of Arts
and Humanities of the Universidad de los Andes, Bogotá, Colombia.


1. Reading other scanners first
-------------------------------

I wanted a scanner of documents for the phone that works without an
account and without sending pages anywhere: the camera finds the page by
itself, the photo is taken when the page is still, the page comes out
straight and clean, its text can be searched, and the result is a PDF,
saved where I want it. Before writing anything I wrote down the features
such an app should have, in capture, cleaning, text and output, and then
looked for free apps that already do some of it.

There were seven worth reading. I cloned each one and read its code,
stage by stage: FairScan (GPL 3, Kotlin), MakeACopy (Apache 2.0, Java), OSS
Document Scanner (MIT, NativeScript with a core in C++), and four older or
smaller ones, OpenNoteScanner, CleanSCAN, doc-skanner and LiveEdgeDetection.
The result was a table of who does what, and a few lessons.

The first was about finding the page. The older apps all do it the same
way: blur the picture, find edges with Canny, take the largest contours,
and keep the first one that simplifies to four corners. This works on a
dark table and fails on white paper over a light one. FairScan uses a small
neural network trained to tell paper from the rest (a segmentation model),
and MakeACopy one of its own that points at the corners. I chose FairScan's
model, which is under the GPL 3 like py-scanner and was trained on a public
set of photos, with the classic method of OpenCV as a fallback for when the
network is not sure.

The second was about text. MakeACopy recognises text with PaddleOCR, which
reads better than Tesseract and covers more scripts, but it brings almost
100 MB of models into the APK. FairScan and OSS Document Scanner use
Tesseract, which is smaller and downloads each language only when it is
wanted. I chose Tesseract, with English and Spanish inside the app. Unlike
FairScan, which only checks the size of a downloaded language, py-scanner
will check each file against a known checksum.

The third was a list of small mistakes to avoid. Several of these apps
order the four corners of a page by quadrant, or by x + y and y − x; both
methods mix the corners up when the page is turned by about 45°. One
measures the straightened page by the shorter sides, and another by the
sides along the axes, so the pages come out with the wrong proportions.
Some write the PDF with iText, whose licence (the AGPL) would bind the app
more than the GPL does. And a few run the analysis of the camera's frames
on the thread that draws the window.

I also read how F-Droid builds FairScan. Its recipe, in F-Droid's own
repository of metadata (fdroiddata), takes OpenCV 4.12.0 from
Maven Central, the machine-learning runtime LiteRT from Google's Maven, and
Tesseract from JitPack, and deletes nothing. So these libraries are
accepted as they are, and py-scanner can use the same ones.


2. A base to build on
---------------------

The second stage made the project itself, before any scanning: the build,
the signing, the release tools, the documentation, and the smallest app
that proves the pieces work together on a phone.

The build, the copy of the signed APK to `dist/` with its OpenPGP
signature, the release script, the store notes and the check of
reproducible builds were copied from py-tagger and renamed; the deposit on
Zenodo (`tools/zenodo.py` and its test) is py-abbr's, as in all my
projects.
py-scanner differs from my other Android apps in one respect: they use no
AndroidX at all, but a scanner needs CameraX for the camera, and for a
window that shows a live camera image with an outline drawn on it Jetpack
Compose is the natural choice. The newest Compose and Activity ask to be
compiled against Android's API 37.1 or later, so the app is compiled
against 37.2, while it still targets API 36, as the others do.

The code is in two parts. `app/` is the Android app. `imageprocessing/` is
the treatment of images, in plain Kotlin for the JVM, with OpenCV's Java
API and nothing of Android. Its tests run on the computer, with the build
of OpenCV for the desktop that OpenPnP publishes; the app brings OpenCV for
Android, which has the same Java API. The idea comes from FairScan, and so
does the way its Gradle files declare it, which I read and followed. It has
one weakness, which FairScan shares: OpenPnP's build stops at OpenCV 4.9,
while the app carries 4.12, so the tests do not run on exactly the same
OpenCV. For the functions used here (perspective transforms, and later
contours and thresholds) the two versions do not differ.

The first code of `imageprocessing/` is the geometry of a page's outline: a
quadrilateral with its corners always in the same order, its area, whether
it is convex, how far its angles are from right angles (the largest cosine
of the four), and the size of the page once straightened. How far an
outline is from a rectangle is measured as OpenCV's own sample
`squares.cpp` does it, by the largest cosine of its angles; CleanSCAN and
OSS Document Scanner took the measure from there. The corners are ordered
by their angle around the centre, which keeps a turned page in one piece;
when two corners tie (a page at exactly 45°), the higher one comes first,
so the order never depends on the input. The straightened size takes the
longer of each pair of opposite sides, so no detail is lost, as
OpenNoteScanner does it, following the four-point transform that Adrian
Rosebrock's PyImageSearch tutorial made common; a better guess, from the
camera's focal length, will come with the detection. Then the straightening
itself: OpenCV's perspective transform, with cubic interpolation, which
keeps small print sharper.

The app, for now, shows the camera and nothing else. It asks for the
permission and says why; if it is refused, the button opens the app's
settings, and the app looks again when it comes back from them. At start it
loads OpenCV and says so at the bottom of the window, which proves that the
native library is in the APK and loads on the phone. It has no backup to
the cloud: scanned documents can be private. FairScan leaves that backup
on, and reading it made me turn it off here.

The size of the APK needed a decision. OpenCV's library for Android is
large, and Android keeps native libraries uncompressed in the APK by
default. A first build came to 142 MB in debug. Most of it was OpenCV for
x86_64, 56 MB on its own, because OpenCV's builds for Intel carry Intel's
IPP routines; but x86_64 is only for emulators and a few Chromebooks. So
the release APK carries OpenCV only for the two ARM processors of phones,
with the native libraries compressed (Android unpacks them on installing),
and the debug build adds x86_64 for the emulator. The release APK is about
20 MB, and there is still one APK for every phone, as in my other apps, so
the release tools and my F-Droid repository work as they are.

One more detail was about reproducible builds. Gradle strips the symbols
from native libraries only when it finds its own version of the NDK; this
machine has another one, so it did not. On F-Droid's build server, with
that NDK, the libraries would be stripped and the APK would differ from the
published one. The build now keeps the symbols everywhere, so the result
does not depend on the machine.

The release key is new, as for each of my apps: RSA of 4096 bits, valid for
100 years, outside git. The OpenPGP key is the one of all my programs.


3. Finding the page
-------------------

The page is found by FairScan's model, as I had decided after the study.
It is a small network (DeepLabV3+ with MobileNetV2, 4.9 MB once quantised)
that its author, Pierre-Yves Nicolas, trained on a dataset of photos of
documents made for FairScan, and published under the GPL 3. It takes the camera's image
reduced to 256 × 256 and says, for each point, how likely it is to be
paper. LiteRT runs it on the phone, on two threads. I did not want a
binary of 5 MB in git, so the build downloads it, as FairScan's build does
and F-Droid accepts, but it checks its SHA-256 first: a changed file stops
the build.

Two details of the model are not written anywhere but in its training
script, and I read them there. Its input is normalised with the mean and
deviation of ImageNet (the default of the library used for training), and
its output has no sigmoid: the values are logits, from about −20 to 20.
Before writing the Kotlin I ran the model in Python on drawn photos, with
both normalisations, to be sure of this.

From the map of probabilities to the four corners there is the hard part.
For it I copied one file of FairScan, `ContourOrientation.kt`, with its
copyright and licence at its head. It does not look for corners: it cuts
the outline of the paper into stretches of steady direction, fits a
straight line to each of the four longest, and takes the corners where the
lines meet. A rounded or folded corner, or a thumb over it, does not spoil
the result. The rest is my own: the map is cut at three levels (0.5, 0.7
and 0.9; FairScan also tries several), the region is cleaned, and of the
quads found, the one that best agrees with the whole map wins. That
agreement is also the confidence of the detection.

To know whether this worked on real photos and not only on drawn ones, I
took the 180 photos of validation of FairScan's dataset, ran the model on
them in Python, and passed its maps through the Kotlin code, comparing the
outline with the page drawn by hand. With one level, 175 pages were found
and 157 well (an overlap of 0.9 or more); with three levels, 178 and 159,
with a mean overlap of 0.945. A quad fitted to the hand-drawn masks
themselves reaches 0.98 in all of them, so what is lost comes from the
model's map, not from the fitting. The photos are under a licence that
does not allow commercial use, so they stay out of the project; the tests
use drawn photos.

When the model is not sure (below 0.85), the classic method of OpenCV
looks too: edges by Canny, with thresholds taken from the image's median,
and the border of the bright region by Otsu's threshold, then outlines of
four sides with angles near right ones, as OSS Document Scanner and the
others do. It is much weaker. On the same photos it found 65 pages of 180,
and its confidence never goes above 0.8, since it cannot tell a page from
a book or a screen. It is there for a phone where the model cannot run.

The outline is drawn over the camera's image only after it has stayed in
place for three frames, as FairScan does, and then it follows the new
position half way each frame, so it does not shake. For the outline to
fall on the right place, the preview and the analysis share the same
visible area (a viewport of CameraX), and the camera is opened only after
the view has its size.

I checked all this in the emulator. Its virtual camera shows a room, and a
picture of a page could not be brought in front of it without a window, so
a test runs on the device itself: it loads the real model through LiteRT,
gives it a drawn photo, and checks the corners. They came out 1.2 pixels
from their place, with a confidence of 0.98, in 124 ms on the emulator.
In the room, with no page in view, the app draws nothing, and analyses a
frame in about 260 ms. The APK grew from 20 to 29 MB: the model, and LiteRT
for the two ARM processors.


Testing
-------

There are 47 tests that `tools/test.sh` runs in parallel, and one more
that runs on a phone or the emulator. 23 test the treatment of images on
the JVM. Six are of the geometry: the order of the corners given in each
of their 24 permutations, the order kept on a rectangle turned from 0° to
85° in steps of 5°, the fixed order of a page at exactly 45°, the area,
convexity and angles, the straightened size, and the scaling of an
outline. Three are of the straightening: a white page drawn in perspective
on a grey table, with a black mark near one corner, comes out white, at the
expected size, with the mark in its top-left corner and in no other, also
when its corners are given in another order. Six are of what surrounds the
model: its input normalised as in the training and in the right order of
rows and channels, the logits turned into probabilities, a page found with
its corners within 3 points of 256 and a confidence above 0.95, a page
found also with a thumb over one corner, and nothing found in an empty map
or a small speck. Four are of the classic method, on drawn photos with
text, uneven light and noise: a page on a dark table, on a grey one, and
turned by 40°, found within 1 % of the diagonal, and nothing trusted in
pure noise. Four are of the choice and the smoothing: a sure model skips
the classic method, an unsure one loses to a better classic outline, the
outline appears only when steady and then follows half way, and a jump or
a loss hides it. Three test the app's resources: every text in English has
its Spanish one, with the same placeholders, no bare apostrophes, and the
licences are there to go into the APK. The other 21 are those of
`tools/zenodo.py`, copied with it. The test on the device runs the real
model, as told in stage 3.

The app was also tried in the emulator (Android 16, x86_64, with its
emulated camera): the request of the permission, Android's dialog, the
camera image filling the window, OpenCV 4.12.0 loaded, and the Spanish
texts. CameraX looked first for a front camera, which this emulator has
not, and retried for some seconds before opening the back one; a phone has
both.

Without the texts of `LICENSES/`, the documentation and Gradle's wrapper,
py-scanner has 54 files of its own (code, resources, icons, build files,
the store texts, tests and tools) with about 4,750 lines: 470 of Kotlin in
the app, 860 in the treatment of images (320 of them FairScan's
`ContourOrientation.kt`), 600 in their tests, and 2,220 in the tools and
their tests.
