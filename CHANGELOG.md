# Changelog

All notable changes to py-scanner, a scanner of documents for Android. The
source is on [GitHub](https://github.com/nivaca/py-scanner).

## Unreleased

- The first version is being made. So far: the camera preview, with the
  permission asked and explained; the page's outline drawn live over it,
  found by FairScan's segmentation model (run with LiteRT) or, when the
  model is not sure, by OpenCV's classic method, and kept steady from frame
  to frame; the straightening of a page; English and Spanish.
