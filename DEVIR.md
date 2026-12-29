# Handoff

The original user demand comes from [ExifEraser issue #55](https://github.com/Tommy-Geenexus/exif-eraser/issues/55). That issue is a concrete workflow pain point, not a promise of revenue. Other apps already strip metadata; the proposed differentiation is preview and control over every clean output filename in an intentionally lightweight tool.

The self-contained HTML prototype is original code under this repository's MIT license. There is no copied ExifEraser code. Use tests/browser-pilot.mjs and tests/check_outputs.py before changing the pilot. Synthetic fixtures were created from scratch with Pillow and intentionally contain fabricated GPS, EXIF artist, XMP/comment or PNG text markers. No personal photo data in the repository.

Do not advertise native or lossless functionality until proven. Never overwrite or delete originals by default. Preserve user data, no API key, no paid dependencies, no advertising, tracking or network access. Use separate branches/PRs for substantive native changes; keep evidence, updated STATUS and acceptance gates.
