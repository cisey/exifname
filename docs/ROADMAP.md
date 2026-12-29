# Roadmap / acceptance gates

## Goal
A very small, offline, ad-free Android photo-privacy utility built for users who want control over output file names before saving cleaned copies. No cloud, no sign-in, no unnecessary storage permission. Keep the original photo safe by default.

## Phase 0 — Web workflow pilot [completed]
- Multi-photo JPEG/PNG intake, thumbnail preview, output naming modes and manual overrides.
- Collision/path validation, metadata-container checks on outputs, partial failure handling, ZIP download.
- Light/dark and compact responsive design. JPEG re-encoding and colour-profile loss explicitly documented. No claim of losslessness or comprehensive forensic privacy.
- Test synthetic GPS, EXIF, XMP, comment and PNG author/location fields; orientation and alpha; ZIP CRC; original bytes; no network; no horizontal overflow at 320/390/1366.

## Phase 1 — Native Android lossless proof [draft in progress]
- Compare licensed container libraries with file-by-file provenance, pinned versions, stable maintenance and actual metadata coverage. Candidate: AndroidX-derived exif-interface-extended, pending license/implementation validation; do not blindly import the old app.
- Prefer a small native UI, Photo Picker or Storage Access Framework, no network permission or broad storage access. No access to user photos except user-selected items.
- Process a clean copy only; preserve compressed image payload where possible, with orientation and colour handling explicit. If an image cannot be independently verified, withhold output and report why. Reject malformed/truncated inputs, unknown chunks, trailing motion-photo data, animated/HDR/HEIC unsupported cases rather than claiming success.
- Verify synthetic GPS/XMP/IPTC/ICC/comment and embedded thumbnail cases, odd orientations, malformed/trailing and duplicate filename cases. Preserve original bytes. Distinguish known metadata stripping from pixel steganography; no claim of complete anonymisation.
- Actual build and APK size, installation (minimum supported SDK to be verified), image picker and save test, Android emulator and physical user acceptance before release. Goal <1 MB if feasible, never a promised size.

An original strict native implementation and local/CI independent synthetic tests are now in the draft. API35 actual install, SAF multi-select/name editing/ZIP save, verified compressed/pixel contents, no packaged permissions and 41,030-byte debug build passed in [run 52620887891](https://github.com/cisey/exifname/actions/runs/52620887891). Physical-device, min-SDK/broader camera compatibility and independent review stay open. See [native proof](NATIVE_PILOT.md) for scope and outstanding acceptance. Do not merge, publish or label release-ready before all gates pass.

## Phase 2 — Product
- Native batch save/share, templated dates only if explicitly retained by user; warn about identifying data in filename.
- Local-only settings, compact UI, EN/TR.
- Release only after independent validation and user approval. No ads/paid services/analytics.
