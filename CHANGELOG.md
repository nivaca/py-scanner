# Changelog

All notable changes to py-scanner, a scanner of documents for Android. The
source is on [GitHub](https://github.com/nivaca/py-scanner).

## Unreleased

- The first version is being made. So far: the camera preview, with the
  permission asked and explained; the page's outline drawn live over it,
  found by FairScan's segmentation model (run with LiteRT) or, when the
  model is not sure, by OpenCV's classic method, and kept steady from frame
  to frame; the straightening of a page; English and Spanish.
- Photos with the shutter, the volume keys, or by themselves once the page
  is still; up to 50 imported from the gallery; the document kept when the
  app is closed.
- The corners moved by hand, with handles on the corners and sides and a
  magnifier; the editor opens by itself when no page is found.
- The page's real proportions, from the camera's focal length; cleaning in
  colour, grey, black and white, for whiteboards, or none.
- PDF in A4 or Letter, black-and-white pages with the fax compression of
  CCITT Group 4; saved in any folder, or shared as a PDF or as images.
- Text recognised with Tesseract, in English and Spanish and in 124 other
  languages downloaded when chosen and checked by their SHA-256, put in
  the PDF as an invisible layer.
- The order of the pages: a page dragged to another place; several
  selected, to delete them together or take them to the start or the end;
  the document reversed, sorted by the date of the photos, or with its
  fronts and backs put together; a deletion or a change of the order
  undone from a bar at the bottom.
- The camera screen: the shutter in the middle, between the import and
  the last page (with the number of pages, opening the grid); with the
  phone turned sideways, the preview fits and the controls go to the sides.
- A review of the scan: the pages one by one, slid with the finger, a
  strip of all of them, tools to retake, crop, rotate, filter and delete,
  the name of the document (which the PDF takes), and "Export" in a sheet
  with the three ways out; beside the page when the phone is sideways.
- "Start over", on the camera, the review and the grid, begins again from
  nothing: one name and one dialog where "Cancel the scan" and "New
  document" did the same.
- Icons on the buttons and in the menus of every screen.
- A page changed several times in a row (turned, its filter changed) is
  no longer made, nor its text read, again for each change.
- Faster photos: the shutter is free again as soon as the camera hands
  over the JPEG, which is kept as it came; the page is looked for in a
  reduced copy; photos of about 12 megapixels. Leaving the camera while a
  photo was being taken no longer closes the app.
- A scan cancelled from the camera screen: its pages deleted and an import
  under way stopped, after a question; the import's progress shown.
