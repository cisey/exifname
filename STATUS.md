# Status — 30 December 2026

Phase 0 functional standalone offline HTML pilot. Tested on Chromium using Playwright 1.56.1 with synthetic JPEG/PNG fixtures; 320/390/1366 CSS px, light/dark, name editing, duplicate/unsafe filenames, sample photos, ZIP generation, original byte comparison, no HTTP(S) requests. Independent Pillow verification: ZIP CRC and names; known synthetic EXIF GPS/artist, XMP/comment and PNG author/location absent; JPEG orientation corrected to 50×90; PNG alpha preserved (60×40). This tests known metadata only. No personal photos, no native Android build, no claims of lossless JPEG or production privacy certification.

Repository initialized as MIT. Pilot SHA and commit are tracked in Git history. No Pages deployment or Play Store publication. Native lossless engine is next, subject to the acceptance gates in ROADMAP.md.

The initial project name was added after delivery of the exact functional pilot; GitHub CI is set up to repeat both generated fixtures and tests in the repository. The name-only change does not yet have a remote CI result.
