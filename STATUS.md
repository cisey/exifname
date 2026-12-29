# Status — 30 December 2026

Phase 0 functional standalone offline HTML pilot. Tested on Chromium using Playwright 1.56.1 with synthetic JPEG/PNG fixtures; 320/390/1366 CSS px, light/dark, name editing, duplicate/unsafe filenames, sample photos, ZIP generation, original byte comparison, no HTTP(S) requests. Independent Pillow verification: ZIP CRC and names; known synthetic EXIF GPS/artist, XMP/comment and PNG author/location absent; JPEG orientation corrected to 50×90; PNG alpha preserved (60×40). This tests known metadata only. No personal photos and no claim of lossless JPEG for the web pilot or production privacy certification.

Repository initialized as MIT. Pilot SHA and commit are tracked in Git history. No Pages deployment or Play Store publication. Native lossless engine is next, subject to the acceptance gates in ROADMAP.md.

The initial project name was added after delivery of the exact functional pilot; GitHub CI is set up to repeat both generated fixtures and tests in the repository. The exact initial main commit 966fde146d70612b08ac96f4605251414a82220c passed [GitHub Actions run 52615712890](https://github.com/cisey/exifname/actions/runs/52615712890).


## Phase 1 draft — native proof
- Original Java 17 strict container parser, no copied upstream source, no third-party runtime dependency. Supported subset: single-scan 8-bit baseline JPEG (1/3 components), non-interlaced PNG; strips known metadata containers, rejects unsupported cases instead of silently degrading.
- Compressed image content independently verified by synthetic fixture tests (31 cases), including actual GPS/artist, XMP/IPTC/comment, JFIF thumbnail; PNG alpha/palette/16-bit, text/EXIF; malformed, CRC, extra entropy, ICC, orientation, motion/HDR, animation and trailing rejection. Source hashes unchanged. Filename-mode and path/Unicode/duplicate checks passed.
- Android code implements real SAF choose-many/read-only and new ZIP destination, per-file previews/names, manual override and all-or-nothing batch. Source hash checked again before writing. No network or broad storage permissions in manifest.
- Build, actual APK size and API 35 picker launch/cancel are acceptance gates in the draft CI workflow. **Do not treat queued CI as passed.** Real selection and destination save on Android, physical device acceptance, broad file compatibility and security review are still pending. No release or main merge. See [native scope](docs/NATIVE_PILOT.md).
