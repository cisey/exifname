# Handoff

The original user demand comes from [ExifEraser issue #55](https://github.com/Tommy-Geenexus/exif-eraser/issues/55). That issue is a concrete workflow pain point, not a promise of revenue. Other apps already strip metadata; the proposed differentiation is preview and control over every clean output filename in an intentionally lightweight tool.

The self-contained HTML prototype is original code under this repository's MIT license. There is no copied ExifEraser code. Use tests/browser-pilot.mjs and tests/check_outputs.py before changing the pilot. Synthetic fixtures were created from scratch with Pillow and intentionally contain fabricated GPS, EXIF artist, XMP/comment or PNG text markers. No personal photo data in the repository.

Do not advertise native or lossless functionality until proven. Never overwrite or delete originals by default. Preserve user data, no API key, no paid dependencies, no advertising, tracking or network access. Use separate branches/PRs for substantive native changes; keep evidence, updated STATUS and acceptance gates.

## Native pilot handoff
- `android/app/src/main/java/io/github/cisey/exifname/Cleaner.java` is a self-contained, original conservative parser (NOT ExifEraser or AndroidX copied code).
- `Names.java` implements strict ZIP-safe Unicode-aware file names; `Batch.java` stages and independently rereads ZIP entry SHA-256/CRC and verifies the destination copy exactly, with synthetic failure-cleanup tests; `MainActivity.java` uses Android SAF to read selected files and create a new ZIP; no source write path. The app remains experimental.
- `tests/native/` uses independent Pillow-generated/decoded fixture images, direct byte comparisons and named rejection cases. `.github/workflows/native-pilot.yml` verifies a pinned Gradle distribution, builds/lints, checks APK size and permissions and tests Android launch/picker cancellation plus synthetic real multi-select/name/save UI scenario, with exact output checked independently. [Run 52620887891](https://github.com/cisey/exifname/actions/runs/52620887891) passed native synthetic API35 end-to-end and produced the 41,030-byte debug APK. Review evidence and real-user acceptance before release.
- Preserve conservative failure behavior; do not add fallback re-encoding or allow new formats until their metadata and rendering behavior is independently tested. Keep originals untouched and do not falsely imply a privacy certificate.
