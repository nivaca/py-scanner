# Changelog

All notable changes to py-scanner, a scanner of documents for Android. The
source is on [GitHub](https://github.com/nivaca/py-scanner).

## Unreleased

- The Zenodo deposit holds the source of the tag as a `.zip`
  (`py-scanner-VERSION-source.zip`, made by `git archive`), with its
  signature, a signed `SHA256SUMS` and the public key; before, it was a
  `.tar.gz`. `tools/zenodo.py` still takes a deposit with a `.tar.gz`, as
  older drafts have.

## 1.4 — 2026-12-11

- An About window, from the settings: the version, what the app does, its author, its licence and the address of its code; and the licences of what the APK carries from others, with the whole text of each.

## 1.3 — 2026-12-11

- The cleaning tells print from light: bands, boxes, photos and pages printed in colour keep their colour instead of turning pale, with no halos along their edges, and shadows still go, also when the shade has another colour than the lit paper.
- Black and white judges each point against its surroundings: text on grey rows and light boxes stays, the edge of a hard shadow no longer becomes a black line, and large dark areas stay black.
- Two more modes of cleaning: soft grey, which removes the shadows without darkening the middle tones (for pencil and photographs), and original in grey, the page only straightened and turned grey.
- Nothing is lost: pictures imported from the gallery are kept as they came, byte for byte and in their own format, instead of being reduced and compressed again; the finished page is made from the whole photo whenever its size needs it; and a retaken photo can be undone, with the old photo kept until then.
- Zoom with two fingers on the camera, from 1× to the camera's most, with a label that says how much; a double tap goes back to 1×. The real proportions take the zoom into account.
- Zoom in the review: two fingers enlarge the page up to five times, one finger moves it while enlarged, and a double tap zooms in or back out; the enlarged page is read at full resolution.

## 1.2 — 2026-12-11

- The text recognition has a panel of its own: the switch at the top, then the languages, those in use first, then those already on the phone, then those that can be downloaded, with a search field. The settings show in one line whether it is on and with which languages.
- The languages have their names in the phone's language, also the variants (Chinese simplified or traditional, Serbian in Latin script, vertical text…), instead of Tesseract's codes.
- A download asks first, shows its progress, can be stopped, and goes on if the screen is left; at least one language always stays in use.
- German in Fraktur no longer appears twice: the second entry was a link of 20 bytes, not data, and could not be downloaded.

## 1.1 — 2026-12-11

- A page is shown as soon as its image is made, without waiting for its text: the text is read afterwards, in the background, one page at a time, and never while the camera is open.
- Exporting the PDF waits for the text still to be read, and says how many pages have it; sharing the images does not wait for it.
- When the languages change, only the text is read again, not the images made again.

## 1.0 — 2026-12-11

- The first version: a scanner of documents that works without the
  Internet (only other languages for the text are downloaded), made only
  of free software, in English and Spanish.
- The page found live in the camera, by FairScan's segmentation model (run
  with LiteRT) or, when the model is not sure, by OpenCV's classic method;
  the photo taken with the shutter, the volume keys, or by itself once the
  page is still; up to 50 photos imported from the gallery.
- The corners moved by hand, with handles on the corners and sides and a
  magnifier; the page straightened to its real proportions, from the
  camera's focal length.
- Cleaning in colour, grey, black and white, for whiteboards, or none, for
  one page or for all.
- Text recognised with Tesseract, in English and Spanish and in 124 other
  languages downloaded when chosen and checked by their SHA-256, put in
  the PDF as an invisible layer.
- PDF in A4 or Letter, black-and-white pages with the fax compression of
  CCITT Group 4, named after the document; saved in any folder, or shared
  as a PDF or as images.
- A review of the scan: the pages one by one, a strip of all of them,
  tools to retake, crop, rotate, filter and delete, and the export in a
  sheet; beside the page when the phone is sideways.
- The order of the pages: dragged in a grid; several selected, to delete
  them or take them to the start or the end; the document reversed,
  sorted by the date of the photos, or with its fronts and backs put
  together; a deletion or a change of the order undone from a bar.
- "Start over" begins again from nothing; the document is kept when the
  app is closed.
- The next photo can be taken at once: the camera's JPEG is kept as it
  came, and the page is looked for in a reduced copy.
