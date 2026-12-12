How py-scanner was made
=======================

py-scanner is an Android app that turns paper into PDF files with the
phone's camera: it finds the page in the picture, straightens it, cleans it
up and makes its text searchable, all on the phone. Nicolas Vaughan began it
in December 2026. It has no desktop program behind it; it was built in the
same way as my other Android apps, and it took its build and release tools
from py-tagger. Its first version came out on 11 December 2026, and the current one is 1.3. Here I explain how it was made, in nineteen stages.

py-scanner is free software, under the GNU General Public License, version
3 or later. It carries FairScan's model for finding the page, under the GPL
3 too; OpenCV, LiteRT, Tesseract (built by Tesseract4Android) with its data
for English and Spanish, the AndroidX libraries (Jetpack Compose, CameraX
and those they need) and the Kotlin standard library, all under the Apache
License 2.0; and Leptonica, libjpeg and libpng, which come with Tesseract,
under licences of their own in the manner of BSD. `docs/THIRD-PARTY.md`
lists them, with the free scanners that were studied before writing it and
the tools that build and test it.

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
fall on the right place, the preview and the analysis shared the same
visible area (a viewport of CameraX), and the camera was opened only after
the view had its size; stage 4 changed this.

I checked all this in the emulator. Its virtual camera shows a room, and a
picture of a page could not be brought in front of it without a window, so
a test runs on the device itself: it loads the real model through LiteRT,
gives it a drawn photo, and checks the corners. They came out 1.2 pixels
from their place, with a confidence of 0.98, in 124 ms on the emulator.
In the room, with no page in view, the app draws nothing, and analyses a
frame in about 260 ms. The APK grew from 20 to 29 MB: the model, and LiteRT
for the two ARM processors.


4. Taking the photos
--------------------

With the page found, the app could take its photos, and the camera screen
changed first. In stage 3 the preview filled the window and the viewport
cut the analysed image to the same visible part. For photos this was
wrong: the photo should hold what one sees, no more and no less. Now the
preview, the analysis and the photo all have the sensor's own shape, 4:3,
and the preview shows the whole of it, with black bands above and below on
a tall phone. The outline falls in its place without any conversion, and
the photo is what was on the screen.

A photo is taken in three ways: with the round shutter, with the volume
keys, or by itself. The automatic photo, which can be turned off, waits
until the outline has stayed still for 1.2 seconds with a confidence of at
least 0.8, and the outline fills in green while it waits. Then it takes one
photo, and only one. For the next, the page must leave the view for three
frames (a hand turning the leaf is enough) and come back. Taking the photo
by itself once the page is still is the idea of OSS Document Scanner, whose
code I only read; the rule of leaving and coming back is mine.

The photo is taken at the sensor's largest 4:3 size and kept as a JPEG.
The page is then searched again in the photo itself, on a reduced copy,
and not taken from the preview, whose image is smaller and a moment older.
The camera also tells its focal length and the size of its sensor, which
stage 6 needs. Photos can also come from the gallery, up to 50 at once, in
the order they were chosen; for these the focal length comes from their
EXIF data, when it gives the equivalent in 35 mm.

A document is a list of pages, each with its photo, its outline, its
filter and its turn, and the page made from them. All of it is kept in the
app's private folder, with an index in JSON that is written whole and then
renamed, so the document survives when the app is closed, and pages that
were being made at that moment are made again when it opens. The pages are
shown in a grid; each one can be opened, given another filter, turned,
moved earlier or later, or deleted.

Three faults came up when I tried this in the emulator. The first photo
came out turned sideways: OpenCV, on reading the JPEG, applies the turn
written in its EXIF data, and the app turned it again by what CameraX says.
Now OpenCV is told to ignore the EXIF. A press of the volume key just after
opening the app was lost, because the camera was not ready yet; now it
waits for the camera. And of three photos imported at once, one stayed
without its page. On every save, the app deleted the files no page used,
and among them was the page that another job was still writing. Now such
files are deleted only when the app starts, and the old files of a page
when it changes.


5. Moving the corners by hand
-----------------------------

No detector is right every time, so the four corners can always be moved
by hand. When no page is found in a photo, the editor opens at once, with
the whole photo as the outline. It has a handle on each corner and one in
the middle of each side, which moves the whole side. While a handle is
dragged, a magnifier above the finger shows the place at three times its
size, since the finger covers just what has to be seen. The outline can be
applied only while it is convex, and a button gives back the whole photo.
The handles on the sides and the magnifier are ideas of doc-skanner, whose
code I read; the editor was written here, in Compose.


6. The real shape of the page, and cleaning it
----------------------------------------------

The rule of stage 2 for the size of the straightened page, the longer of
each pair of opposite sides, is right only when the photo is taken from
straight above. From the side, the far edge looks shorter and the page
comes out stretched: an A4 sheet seen at 40° came out with its proportions
off by more than 0.05. With the camera's focal length the perspective can
be undone. From the four corners one gets the directions of the two sides
in space, and from them the true ratio of width to height. The method is
that of Zhengyou Zhang and Li-wei He, "Whiteboard scanning and image
enhancement" (Digital Signal Processing 17, 2007, 414–432), and I wrote it
from the article. FairScan reaches the same result by vanishing points; from
it I took the idea of asking the camera for its focal length. When the
camera does not tell it, the method estimates it from the outline, if the
page is tilted on both axes, and otherwise takes 0.75 of the photo's long
side, which is near that of most phones. The same A4 sheet now comes out
within 0.005. The page keeps the larger of the sizes the simple rule gives,
so no detail is lost, up to 3,508 pixels, an A4 page at 300 dpi.

The cleaning starts from an old and common method. The light on the paper
is estimated across the page: the text is erased by a maximum filter on a
copy of 256 pixels, and what remains is smoothed. Then each channel of the
page is divided by it. Shadows and the colour of the light go, and the
paper becomes white. MakeACopy and LiveEdgeDetection do something like it;
I read their code and wrote this anew. On this each mode adds its own
touch. Colour keeps the colours; grey darkens the middle tones a little;
black and white takes one threshold for the whole page, Otsu's, kept
between limits, which serves once the paper is even; the mode for
whiteboards makes the colours stronger and the board white; and the
original is only straightened. The default mode is chosen in the settings.

Two weaknesses remain, and I saw them in a test PDF. Photographs printed
on a page come out too hard in colour, and black and white loses the text
printed over bands of colour. For such pages grey, or the original, is
better. Stage 16 came back to both.


7. The PDF
----------

For the PDF I did not want a library. iText is under the AGPL, and a
scanned document needs very little of PDF: one image for each page and,
for the text, an invisible layer over it. So `PdfWriter` writes the file
itself, object by object, with its table of cross-references, in some 240
lines.

The images go in as they are. A page in colour or grey is a JPEG, which
PDF holds without decoding it (the filter DCTDecode), so it is compressed
only once. A page in black and white is compressed with the fax method of
CCITT Group 4, which PDF also knows (CCITTFaxDecode) and which nothing in
Android or OpenCV writes. I wrote the encoder from the ITU-T recommendation
T.6, with the tables of codes of T.4, which it uses as well. A page of text
that takes some 250 KB as a JPEG takes 20 KB in this way. In the PDF, the
long side of each page has the length of the paper chosen in the settings,
A4 or Letter, and the image gives the other.

The document is saved in any folder through Android's own dialog, which
also reaches the folders that apps of synchronisation watch; or it is
shared with other apps, as a PDF or as images, from a temporary file in the
app's cache.

The release build had one fault that the debug build did not have. R8,
which shrinks the code, moved the class `PdfWriter` to another package,
and the font of the text layer, which was found by a path relative to that
package, was not there any more. The PDF stopped halfway, a file without
pages. Now the font is found by its full path, and a PDF that fails is
deleted from the folder, not left there.


8. The text
-----------

The text is recognised with Tesseract, as decided in stage 1, through
Tesseract4Android, which builds Tesseract 5.5.1 for Android with
Leptonica, libjpeg and libpng, and which F-Droid already accepts. It comes
from JitPack, and the build may take only that library from there. The
data of each language are those of tessdata_fast, the smaller and faster
models, at a fixed commit. English and Spanish go in the APK: the build
downloads them and checks their SHA-256, as it does with the model.

The other languages (121 of them, as stage 15 tells) are listed in the
app, with their names in the phone's language and the size of each file,
and each one is downloaded when it is chosen. The file is checked against a table in the APK, with
its size and its SHA-256, before it is used. To make that table I
downloaded every file once and compared each one with the SHA-1 that git
keeps of it. This download is the only thing for which the app uses the
internet.

A page's text is recognised on the cleaned image, and its words are kept
beside the page with their boxes; when the languages change, the text is
read again. (At first the text was read when the page was made; stage 14
tells why it is now read apart.) In the PDF the words go into
an invisible layer, in the manner of Tesseract's own PDF output, whose
`pdfrenderer.cpp` I read: a font whose glyphs are all empty, placed word
by word on its box, stretched to its width, and drawn in the mode that
draws nothing. The font itself, a file of 573 bytes, is copied from
Tesseract (`pdf_ttf.h`). Text copied from the PDF comes out as it was
written, with its accents.

All of this made the APK grow from 29 to 43 MB: Tesseract and its
libraries for the two processors, and 6 MB of the data of English and
Spanish.


9. Putting the pages in order
-----------------------------

Until then a page could be moved only one place at a time, from its own
view, and deleted one by one, after a question. For a document of twenty
pages that is too slow, so the grid of pages became the place where they
are put in order.

A page touched and held lifts under the finger and can be dragged to any
place; the others make room as it passes over them, and near the top or
the bottom of the screen the grid scrolls by itself, faster the nearer the
finger is to the edge. The grid of Compose has no dragging of its own. I
read the example that AndroidX gives of it, `LazyGridDragAndDropDemo.kt`,
under the Apache License 2.0, and wrote mine on the same lines, with one
difference: the dragged page takes the place of the page under the finger,
not of the page under its own middle, which with pages this large felt
more natural. A page held and let go without moving is selected instead,
and while some are selected, a touch selects or unselects one. The
selected pages can be deleted together, or taken to the start or to the
end of the document, keeping their order. With TalkBack nothing can be
dragged, so each page also offers the actions of moving one place earlier
or later.

The order of the whole document has a menu of its own. It can be
reversed, or sorted by the date of the photo: the moment it was taken, for
the camera's, and for those of the gallery the date in their EXIF data,
with its time zone when the photo has one. The index of the document now
keeps that date; pages made before it have none, and go first. These
dates are read with AndroidX's ExifInterface, which CameraX already
brought, since the reader of Android 10 does not know the fields of the
time zone. The third choice is for sheets printed on both sides. Without a
feeder, the easiest way is to photograph all the fronts, turn the stack
over and photograph all the backs, which then come from the last sheet to
the first. "Fronts and backs" puts them together: front 1, back 1, front
2, back 2, and so on, after a question about whether the backs came in
reverse or in order. With an odd count, the last front stays without its
back.

Deleting no longer asks first. A bar at the bottom says how many pages
were deleted instead, with a button to undo it, and a change of the order
can be undone in the same way. The files of a deleted page stay while the
bar can still bring it back, and go when the bar closes, when another
change is made or when the grid is left. If the app is closed before
that, they go when it opens again, with the other unused files, as told
in stage 4.

One fault showed at once in the emulator. After the order was reversed,
the grid jumped to the end: Compose keeps in view the page that was at
the top, wherever it goes. Now, before each change of the whole order, the
grid is told to stay where it is, as the dragging already did when the
first visible page moved.

The camera screen was put right at the same time. The shutter was not in
the middle: the slots beside it, the last page on the left and the button
"Done" on the right, had different widths. Now the bottom row has three
slots of the same width: the import from the gallery on the left, the
shutter in the middle, and on the right the last page, with the number of
pages on a badge, which opens the grid as "Done" did. Above are only the
automatic photo, on the left, and the settings, on the right. With the
phone turned sideways the preview used to come out taller than the
screen, because it always took the whole width. Now it fits on either
side, and the controls go in two columns beside it.

A scan could not be given up from the camera, only from the grid, with
"New document" in the menu of the export. Now the camera screen has
"Cancel" at the top left, beside the automatic photo, whenever there are
pages or an import is under way. After a question that says how many
pages will go, it deletes them and stops the import. Work that had
already begun does not come back afterwards: each scan has a number,
which grows when it is cancelled, and a photo or an import that ends under
an older number deletes its file instead of adding a page. Pages still
waiting to be made are skipped. While photos come from the gallery, a
line above the shutter says how far it has got ("Importing 3 of 12…").


10. Reviewing the scan
----------------------

Between the camera and the grid there was only the view of a single
page, reached from the grid, with a row of buttons in words. I wanted one
screen where the scan is looked over page by page, right after the
photos, and from which it is saved. The camera's thumbnail now leads
there, to the last page taken.

The screen is dark, like the camera. The page fills the middle, as large
as it fits, and the others are reached by sliding it sideways; a label
below says which page it is, of how many. Above are the way back to the
camera, the name of the document and the sharing of the PDF. The name is
new: "Scan" and the date the first page was taken, in the phone's
language, until it is touched and changed. It becomes the name of the PDF
file and its title inside the PDF, and characters that no folder accepts
become hyphens.

Below the page is a row of tools, each an icon with its name. "Retake"
goes back to the camera, which says in a yellow label which page the next
photo replaces; the new photo takes the old one's place and keeps its
filter, and "Cancel" or the back key leave the page as it was. "Crop"
opens the corner editor of stage 5, "Rotate" turns the page, "Filters"
shows the cleaning modes, with a button that gives every page the same,
"Reorder" opens the grid of stage 9, and "Delete" deletes the page, with
the bar to undo it. Deleting the only page would delete the whole scan,
so then the app asks first. At the bottom, "Keep scanning" returns to the
camera, and "Save PDF" opens Android's dialog to save; the arrow beside
it gives the other exports, to share the PDF or the images, and the
start of a new document.

The icons are those of Material Design, from the library of extended
icons of Compose, under the Apache License 2.0; R8 keeps in the APK only
the few that are used. The other buttons of the app got their icons too,
before their words, and so did the entries of the menus; in Spanish, whose
words are longer, the title of the grid would then have taken two lines,
so it now shrinks a little instead. With this screen two old faults of the dark
screens came to light, since the clock and the icons of the system bar
were drawn dark over them. Now the camera, the review and the corner
editor ask for them in light colours.


11. Faster photos
-----------------

From the press of the shutter to the moment it could be pressed again,
the app did much more than needed. It decoded the whole JPEG, turned it,
compressed it again at quality 95 and saved it, and looked for the page
in it, all before letting the shutter go; and the photo was taken at the
largest size of the sensor, which on a phone of 50 megapixels can be all
of them. I measured each step on the computer, in OpenCV, on a photo of
12 and of 50 megapixels: decoding took 104 and 445 ms, turning 18 and 66,
compressing again 146 and 608, while writing the JPEG as it came took 4
and 20, and decoding it at a quarter of its size 57 and 243. A phone is
several times slower than the computer.

So the camera's JPEG is now kept as it came. The turn it needs is kept
in the page, and the two places that read the photo, the making of the
page and the corner editor, turn it as they load it. The page is looked
for in a copy that libjpeg decodes already reduced, to a half, a quarter
or an eighth, as long as its longer side keeps the 960 pixels that the
classic method uses; the model needs only 256. The photo is asked of the
camera at about 12 megapixels (4000 × 3000), with the camera's mode for
speed rather than for quality: a page is made at 300 dots per inch at
most, 3508 pixels on an A4, so more pixels were only time. And the
shutter is free again as soon as the camera has handed over the JPEG.
The photos are then handled one at a time, in the order they were taken,
while the next is taken, and the thumbnail counts them with a spinner
until they are pages.

With photos taken this fast, a page without an outline could no longer
open the corner editor by itself in the middle of a series, since the
next presses of the volume key went to the editor. It opens now only when
no other photo is on its way; otherwise the review shows the warning, and
"Crop" mends it. Trying this, the emulator found an old fault: leaving
the camera while a photo was being taken closed the app. CameraX reports
such a photo as failed, on the thread of the camera, and the screen had
already shut that thread before letting the camera go. Now it lets the
camera go first.

Then I read the whole of the app's code again, to put it in order. The
export, which the grid and the review share, went to a file of its own,
with the menu entries that both repeated; the dialogs to cancel the scan
and to start a new document, written two and three times, are now written
once. There was also work done for nothing: a page turned three times in
a row was made three times, and its text read three times, which on a
phone takes seconds each. Now work for a page that has changed since it
was asked is left undone before it starts, and its text is not read if
the page changed while it was being made. The line that shows the work
could also go away too soon, when one of two jobs of the same page
ended; it now stays while any of them goes on.


12. Starting over, and the review again
---------------------------------------

There was no clear way to start again from nothing. "Cancel" on the
camera and "New document" in two menus did the same thing under two
names, and the second was hidden in the export. They are now one, "Start
over" ("Reiniciar" in Spanish, short enough for the camera's top corner),
with one dialog that says how many pages go and that the name is
forgotten. It is on the camera, at the bottom of the review, and in the
grid's export menu; while a page is being taken again, the camera's
corner still says "Cancel", which only leaves the page as it was.

The review changed more. The name is now at the top left, with a pencil after it and, under it,
the page shown and how many there are; on the right, a button opens the
grid, which took the place of the tool "Reorder". Under the page runs a
strip with all the pages, small: the one shown is framed, a touch goes to
any other, and a last place with a camera adds pages, as "Keep scanning"
did. The five tools left sit in a rounded bar, each icon in a small pill
that lights up while its panel is open. At the bottom are "Start over"
and "Export", which raises a sheet with the three ways out, each with a
line saying what it does. The colours are those of the app's dark theme,
which follows the phone's wallpaper, no longer a fixed black and grey.

Moving the export into a sheet showed a trap. Android's dialog to choose a
folder answers after the sheet has closed, and the launcher that waits
for the answer lived inside the sheet, so it would have been gone and the
PDF never written. It now lives with the screen. And with the phone
turned sideways the page was left as a thin band between the bars; there
the tools and the buttons now go into a column beside it, and the strip
is left out.


13. The first release
---------------------

The first release, 1.0, came out on 11 December 2026. The project got its
repository on GitHub, where the release carries the APK, `SHA256SUMS`,
their signatures and the public key, each signature checked first with
only that key; py-scanner became the ninth app of my F-Droid repository,
with its key and the SHA-256 of its Android certificate; and the source of
the tag went to Zenodo, whose concept DOI, 10.5281/zenodo.25104482, leads always
to the newest version. The changelog, which had grown as a diary of the
work, was rewritten as the notes of a first version, with the first point
short enough to lead the notes of the stores, which may not pass 500
characters.

One thing slipped through. The README still said that the app had no
release, and Zenodo takes the README of the tag as the description of the
deposit; the README was mended at once, and the record's description with
it.


14. The text in the background
------------------------------

After a photo, the page took some five seconds on my phone to be shown.
I timed each step on the computer, on one core: reading the photo and
turning it upright took about 90 ms, straightening and cleaning 10 to 30,
writing the image 5 to 30, and reading the text of a dense A4 page 2.2
seconds. Neither the number of languages (English alone, or with
Spanish) nor the size of the image (2,000 pixels or 3,500) changed that
much, and Tesseract was not faster with more cores. A phone is several
times slower. The fault was not the reading but where it was: the page
was shown only once its text was read, and each page waiting for its
text held one of the two places of work, so that the next pages were not
even made until then.

So the text is now read apart. The finished image goes to the screen as
soon as it is written, and a reader of its own, one page at a time,
takes the pages that have an image but no text. It never works while the
camera is open, since the camera, its live outline and the next photo
want the processor; it starts again when the camera is left, in the
review or the grid, where the pages are usually looked at for a while.
A page changed while its text is read gets its new text later, and the
old one is thrown away; if the languages change, the words of every page
are dropped and read again, without making the images again. An image
whose text cannot be read (no language, or a failure of Tesseract) is not
tried again, so that the reader does not turn in circles.

The PDF needs the text, so its export waits for it: if some page is not
read yet, the reader works even with the camera open, and a line over
the page says how many pages are read ("Reading the text for the PDF: 8
of 11 pages"). The images need no text, and their export waits only for
the images. The first try of this in the emulator failed at once: the
count of pages read was written from inside the block that Compose
watches, where nothing may be written; it is now written by whoever
waits.


15. The text recognition on a panel of its own
----------------------------------------------

The languages were a list of 124 boxes at the foot of the settings. The
two in use were somewhere in the middle, under E and S; the variants
showed Tesseract's codes, as "Chinese (sim_vert)" or "Azerbaijani
(cyrl)"; one touch started a download without asking; and a download
stopped if the settings were left before it ended.

Now the text recognition has a panel of its own. The settings keep one
line that says whether it is on and with which languages, and opens the
panel: the switch at the top, and the languages below it. First come
those in use, each with a button to stop
using it, except the last one, since the text cannot be read with no
language; then those already on the phone and not in use, which a touch
puts in use and, if they were downloaded, can be deleted; and at the end
those that can be downloaded, with their size and a search field. A
download asks first, with the size and where the file comes from; it
shows its progress, can be stopped, and goes on if the screen is left,
since it now belongs to the app and not to the screen. When it ends, the
file is checked and the language put in use.

The names come from the phone, which knows them in its own language. For
the variants, the code is first turned into a tag that the phone can name
with its script ("zh-Hans", "sr-Latn", "de-Latf"), and what Tesseract adds
for vertical text or historical spelling is said in words. The phone does
not always know a three-letter code: the computer's Java gave "English"
also in Spanish, and "Bod" for Tibetan, until each code was first turned
into its two letters where there are two. A test checks that no language
of the table is left with a code for a name, in English or in Spanish.

The table had one false entry. In tessdata_fast, `frk` (German in
Fraktur) is not data but a link of 20 bytes to `deu_latf`; downloaded, it
would have failed its check. It was taken out, so the table now lists
123 languages, English and Spanish among them; the 124 of stage 9 were
counted wrong, with these two inside. While the languages are being
chosen the text is not read, and once they change, the words of every
page are dropped and read again with the new ones.


16. Cleaning that tells print from light
----------------------------------------

The two weaknesses of stage 6 had one cause, and I found it once I had real
photos to look at: the 117 photos of FairScan's set of validation whose
corners are marked, straightened as the app does it and passed through the
cleaning. The light was estimated as what is left once the text is erased,
and a maximum filter only erases what is small. A coloured band wider than
a few letters, a box, a photo or a whole green page survived it, was taken
for paper under coloured light, and was "corrected" towards white, with
halos of colour along its edges. In black and white the fault showed the
other way round: one threshold for the whole page turned a narrow grey row
of a table into a black bar with its text inside, lost the text of light
boxes and faint pen, and drew the hard edge of a shadow as a thick black
line.

The light is now measured on the paper alone. The question is which parts
of the page are paper, and colour does not answer it: in one photo the lit
paper was bluish and the shaded paper neutral grey, as far apart as white
paper and a pink band. What answers it is the edge. A shadow fades in, and
even a hard one leaves only a soft step on the small copy; a printed area
begins at once. So the small copy, without its letters, is cut along its
sharp steps, and each area is judged by itself: it is paper if a fifth of
it at least is bright and of the paper's colour, which shaded paper joined
to the lit paper always is, and a band or a photo closed off by its edges is
not. Inside the paper, points of a strong colour are taken as print too,
for bands whose edge is weak somewhere. The light is then measured where
there is paper and filled in under the rest from the paper around it, at
three scales, by a normalised convolution (Knutsson and Westin, 1993): the
light is blurred together with a mask of the paper and divided by the
blurred mask. All this runs on the copy of 256 pixels, in a few
milliseconds; the code is in `PaperLight.kt`. The colour mode also darkens
its middle tones a little less than before.

Black and white now judges each point against its own surroundings, by the
threshold of Sauvola and Pietikäinen ("Adaptive document image
binarization", 2000): black if darker than the mean around it, lowered by
an amount that depends on how much the surroundings vary. Text on a grey
or coloured row stays black and the row goes white, but for a thin
outline; a shadow's edge, already softened by the even light, leaves
nothing. I tried its constant k at 0.2, 0.15 and 0.1: at 0.2 thin and
faint strokes broke, at 0.1 the shadow's edge began to show again, and
0.15 kept the strokes of print and pen whole without it. On its own, the
method turns a large black area into its outline, so what is very dark
(below 100 of 255) is always black. The mean and the deviation are taken
at half the size: on seven pages fewer than 0.8 % of the points changed,
and the memory needed went down to a quarter, which matters at 3,508
pixels. A page that size takes 50 to 110 ms per mode on the laptop.

I tried each step on twelve hard pages first (magazines with photos and
bands of colour, forms in shadow, a table with grey rows, a letter crossed
by a hard shadow, a map, a notebook) and then on all 117, in a copy of the
code in Python, and only then wrote it in Kotlin; on the same pages the two
differed by less than one level of colour on average. The photos stay out
of the project, as in stage 3. Some things are not mended: pencil that is
faint in the photo stays faint, and photographs in black and white are
still only a rough sketch.

Two modes of grey were added then. Grey darkens the middle tones, which
helps print but hardens pencil and photographs; "soft grey" removes the
shadows in the same way and leaves the tones as the even light gives them.
"Original in grey" only straightens the page and turns it grey, with its
shadows and the tone of its paper, as "original" does in colour. Both are
stored in one channel, like grey, so their pages are smaller in the PDF.


17. Nothing lost
----------------

Every change to a page was already a setting and not a change of pixels:
the corners, the turn, the rotation and the mode of cleaning are kept in
the page, and the finished image is made again from the photo whenever one
of them changes. A page cropped, turned or cleaned can always go back to
what it was. But three things still lost part of the photo, and I wanted
none to.

A picture imported from the gallery was decoded, reduced to 4000 pixels
at most, and saved again as a JPEG of quality 95. Now the file is copied
as it is, byte for byte and in its own format (JPEG, PNG, WebP, HEIC or
AVIF), and the turn its EXIF asks for is kept in the page, as with the
camera's photos. OpenCV reads the first three; HEIC and AVIF go through
Android's decoder. Only a picture that its EXIF mirrors, or one that
cannot be read here, is still decoded upright and kept as PNG, which
loses nothing more.

The finished page was made from the photo decoded whole. With originals
of any size kept, a picture of 64 megapixels would need 190 MB only to be
read, so the photo is now read reduced by a half, a quarter or an eighth,
but only while the page inside it keeps the 3508 pixels of a finished
page, and always enough that its longer side stays under 8000. A page
that fills little of a large photo keeps all its pixels.

"Retake" deleted the old photo at once. Now the new photo takes the
page's place with a bar to undo it, "Photo taken again", as a deletion
has. Undone, the old photo comes back with its corners, its turn and its
filter, and the new one goes; the old file is deleted only when the bar
closes.


18. Zooming in
--------------

The review showed each page whole, which on a phone is too small to judge
whether a line of small print or a pencil note survived the cleaning. Now
two fingers zoom the page shown, up to five times, about the point between
them, and one finger moves it while it is enlarged; a double tap zooms to
two and a half times at the point touched, or back to the whole page.
The difficulty was the pager, which also listens to one finger. So with
no zoom one finger is left to it, and the page slides to the next as
before; zoomed, the pager stops sliding, and the back key first brings the
page back whole. The page never moves past its own edges. While zoomed it
is read from its file at up to 4000 pixels instead of 2000, so the
enlarged text is sharp. Another page, a turn or new corners start without
zoom; a new filter keeps it, so that two modes can be compared at the same
place.

The camera got the pinch too, for a small page far away or a page that
should fill the photo. There the zoom is the camera's own (CameraX's zoom
ratio), so the preview, the image in which the outline is looked for and
the photo are cut alike, and the outline stays on the page. A label at the
bottom of the image says how much ("2.5×"), and a double tap goes back to
1×. It never goes under 1×: on some phones that is the ultra-wide lens,
whose distortion bends the edges of a page. A zoomed photo has a longer
focal length in its pixels, as if taken with a longer lens; since the real
proportions of stage 6 depend on it, the focal given with the photo is
multiplied by the zoom. In the emulator, a photo at 3.1× was kept with a
focal of 5860 pixels against 1914 without zoom.


19. An About window
-------------------

The app said nowhere which version it was, who made it, or under which
licence, and the notices that some of the libraries in the APK ask to go
with it were only files among its assets. Now the last line of the
settings, "About py-scanner", shows the version under it and opens a
window with what the app does, its author and address, its licence, the
address of its code, and the sentence that libjpeg asks of every program
that carries it ("based in part on the work of the Independent JPEG
Group"). Its button "Licences" lists what the APK carries from others,
each with its version, its holders and its licence; a touch shows the
whole text of that licence, read from the assets, where it can be
selected and copied. The list and the way the texts are made to wrap on a
narrow screen come from py-tagger, whose About window was the model; there
it is a dialog of Android's views, here one of Compose. The list must say
what `docs/THIRD-PARTY.md` says, and a test checks it.


Testing
-------

There are 87 tests that `tools/test.sh` runs in parallel, and one more
that runs on a phone or the emulator. 45 test the treatment of images on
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
a loss hides it.

Four test the real proportions: an A4 sheet projected by a camera of known
focal length, tilted and turned in several ways, gives back 210 / 297
within 0.005, and within 0.01 when the focal length is estimated; at 40°
the simple rule misses by more than 0.05; and the size loses no detail.
Eight test the cleaning, on drawn pages with text and a shadow on one side.
With a yellow light, in colour the paper comes out white and neutral and
the text dark; in grey too; in black and white only black and white
remain, with the text black also in the shadow; the original is left
untouched. Soft grey removes the shadow too, but leaves the text lighter
than grey does; the original in grey is the photo turned grey and nothing
more, shadow included. A green band with sharp edges stays green and does not lighten
in the shadow, while the paper around it goes white; in black and white, a
narrow grey row of a table keeps its text black and goes mostly white, and
a large black area stays black.
One tests how much a photo is reduced as it is decoded: an eighth at 50
megapixels, a quarter at 12, no less than 960 pixels on its longer side.
Three test the automatic photo: one photo after the hold, another only
after the page has left, and none for an unsure outline. Three test the
fax compression, through a decoder that is not mine, the TIFF reader of
Java: runs of every length from 0 to 2,600, lines like those of text,
noise and the edge cases come back pixel by pixel, and a page of text
takes less than a twentieth of its size without compression. Three test
the PDF: the table of cross-references points at its objects, the pages
carry their images and their text, and without words there is no font.

Five test the app's resources: every text in English has its Spanish one,
with the same placeholders, and so does every text with a number (1 page, 2
pages); there are no bare apostrophes; the licences are there to go
into the APK; and each entry of the list of licences has its text in
`LICENSES/`, and its name, address and version in the documents of third
parties. Six test the order of the pages: a page moved, and nothing
moved out of the list; the selected pages taken to the start or the end in
their order; fronts and backs put together with the backs reversed or in
order, and with an odd count; and the dates of EXIF read with and without
their time zone, and refused when empty or impossible. Four test the names
of the languages: plain ones, those with a script, the variants, and that
no code of the table is left without a name in English or Spanish. Three
test how much the original photo is reduced as it is read: a page of 12
megapixels read whole, a large page reduced only while it keeps the
finished size, and a small page in a huge photo. Three test the zoom: the
point between the fingers stays put, the scale stays between one and five,
and the page always covers its box. The other 21 are
those of `tools/zenodo.py`, copied with it.
The test on the device runs the real model, as told in stage 3.

The app was also tried in the emulator (Android 16, x86_64, with its
emulated camera). The first stages: the request of the permission, the
camera image, OpenCV loaded, and the Spanish texts. Then the photos, with
the shutter and with the volume key; the corner editor, which opened by
itself on a photo of the virtual room, where there is no page; three
photos of FairScan's set of validation, imported from the gallery and
found, straightened and cleaned; a PDF saved through Android's dialog, which
`qpdf --check` found without errors and whose text `pdftotext` gave back;
the sharing; and French downloaded in the settings (1.1 MB), checked and
used. The release build was tried there too, built for once with x86_64
(`-PwithX86`); it was there that the fault of the font showed. Then the
order of the pages, on six imported pages: a page dragged from the first
place to the fourth, and another from the top to the bottom of the grid,
which scrolled by itself; two pages selected and deleted, and the deletion
undone; the order reversed, sorted by date and put together as fronts and
backs, each checked in the index of the document; and a page deleted from
its own view, whose files went when the bar closed. The `draganddrop`
command of adb does not hold before it moves, so the drags were sent as
single touch events: down, a pause, the moves and up. The review was
tried on three imported pages: the pages slid, the filters, a name typed
and the PDF saved under it ("Kant Genius and Artist.pdf", with that
title inside, for `pdfinfo`), a page taken again with the shutter, which
kept its place, and a deletion undone. The faster photos were tried with
series of three presses of the volume key, leaving the camera in the
middle of a photo, three times: no fault, and every page upright. A page
turned three times in a row ended at 270 degrees with one finished image
and one file of words, and nothing left of the work for the first turns. The new review was
tried in both languages and both ways of holding the phone: a PDF saved
from the sheet reached its folder, with its 11 pages and its title;
sharing the PDF and the images opened Android's panel; and "Start over"
left an empty document, no files but its index, and no name. The text in
the background was tried with a photo of the virtual room, made 1.2
seconds after the shutter, and with dense pages of text, imported three
at a time: made 2.9 seconds after the import, with no text read while
the camera stayed open; read in the review; and, when the PDF was shared
at once, the export waited with its line of progress and gave a PDF of
11 pages whose text `pdftotext` gave back. The panel of the text
recognition was tried in English and in Spanish: the switch, whose state
the line of the settings showed at once; the search, the names of the
Chinese variants, a download asked for, shown, put in use and checked,
another stopped half way with nothing left of it, one more that ended after the
screen was left, a language taken out of use and then deleted, the last
one in use that could not be taken out, and the text of the 14 pages read
again after the change. The originals were tried with five pictures
imported at once: a JPEG that its EXIF turns, a PNG, a HEIC, a mirrored
JPEG and one of 64 megapixels. The four kept as they came had the same
SHA-256 as the files in the gallery, the mirrored one was kept upright as
PNG, and all five pages came out right. A page taken again and undone got
its old photo back, and the file of the new one went. The emulator's
`input` command has no second finger, so the zoom was tried with touch
events written to its touch device (`sendevent`, with a pressure, which
it needs): a pinch in and out, panning to the edges, a swipe that moved
the zoomed page and not the pager, double taps, a filter changed while
zoomed, and the back key; and on the camera, a pinch to 3.1× and to the
emulator's most, 10×, a pinch back to 1×, and a double tap. The About
window was opened in English and in Spanish, with the list of licences
and the texts of Leptonica's and of the GPL; a change of language with
the GPL open kept it open.

Without the texts of `LICENSES/`, the documentation and Gradle's wrapper,
py-scanner has 93 files of its own (code, resources, icons, build files,
the store texts, the table of languages, tests and tools) with about 10,460
lines: 4,030 of Kotlin in the app, 1,820 in the treatment of images (320
of them FairScan's `ContourOrientation.kt`), 1,170 in their tests, and
2,220 in the tools and their tests.
