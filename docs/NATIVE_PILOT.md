# Native Android pilot: bounded lossless proof

This is a **draft**, not a release or a comprehensive privacy guarantee.

## Supported subset and what "lossless" means

- 8-bit baseline single-scan Huffman JPEG, grayscale or three-component: compressed scan including restart markers, Huffman/quantization tables and frame headers are preserved byte-for-byte. The engine checks expected MCU/block count, entropy symbols/padding and end-of-image; only known removable metadata (including explicitly recognised Photoshop/IPTC resources) is discarded and JFIF thumbnail removed. Canonical JFIF density and valid Adobe transform remain for rendering.
- Non-interlaced static PNG with standard colour types and valid CRC: IDAT bytes are preserved, and deflate stream is validated for declared row size and filter bytes; indexed palette samples are reconstructed and range-checked. PLTE/tRNS and recognised rendering-related chunks remain (gAMA/cHRM/sRGB/pHYs/sBIT/bKGD); text chunks, eXIf and tIME are removed. Rendering chunks are not claimed to be identifying-data-free.
- Both outputs are parsed again for idempotence and structural raster hash equality. On Android the clean result must independently decode to a thumbnail and have matching dimensions. Fixture tests independently compare actual Pillow-decoded RGBA pixels and exact JPEG scan or PNG IDAT bytes. The code does not comprehensively validate every possible codec semantic or defective rendering edge case.
- EXIF orientation other than 1 is explicitly refused rather than silently rotating or mirroring. XMP with orientation references, HDR gain maps or motion flags refused. ICC/profile APP segments, progressive/multi-scan JPEG, CMYK, HEIC, animated/interlaced PNG, unknown segments/chunks, malformed/truncated supported containers and trailing bytes are refused. This may refuse photos produced by common cameras; it is a bounded pilot, not a general photo cleaner.
- Known EXIF/GPS, artist, standard XMP, Photoshop/IPTC, JPEG comments/thumbnail, PNG text/time removed on supported inputs. No promise to remove identifying details in pixels, pixel steganography, hidden data inside valid compressed raster or every proprietary form of metadata. User-selected file names themselves can expose private information.

## Android usage

1. Choose 1–20 supported photos via Android's system document picker.
2. Review clean-preview thumbnails, choose original + suffix, prefix + 3-digit sequence or random names, optionally edit each resulting filename stem (extension follows inspected file format).
3. Review rejection reasons and correct duplicate/unsafe filenames. The complete batch is withheld if any selected file fails.
4. Verify again, create a ZIP in private temporary cache, reread and verify actual staged entry names/CRC/SHA-256, then use the system Save dialogue. Only the newly created destination is written, then reopened and compared byte-for-byte to the verified staged ZIP. This is required before a successful save message. Source hash checked again at export to prevent accidentally processing changed source content. Cancellation discards the cache ZIP; write failure is reported, not silently considered success. A failed destination write can leave a partial file to discard manually. No original is renamed or modified.
5. App uses no Internet/storage permission, account, ad or tracking SDK. System document providers can be local or cloud-backed; the app does not connect to these services itself. No user photos in tests.

Limits: 20 MiB/file, 16 MP/photo, max 16,384 px per side, 120 MiB/batch, 20 files. A file exceeding a limit is refused. Pilot is English with system light/dark mode. Preview uses reduced-resolution decode, not full-size rendering. Process death discards unsaved work. Synthetic API35 multi-select/save testing passed on the real Android system picker. More robust state restore, localization, additional UI/error cases, actual low-memory device tests, independent review and broad camera compatibility are outstanding.

## Reproduce

OpenJDK 17+ and Pillow 13.0.0:

```sh
mkdir -p /tmp/exifclasses
javac -d /tmp/exifclasses android/app/src/main/java/io/github/cisey/exifname/{Cleaner,Names,Batch}.java tests/native/{NamesCheck,BatchCheck}.java
python tests/native/test_cleaner.py --classes /tmp/exifclasses
java -cp /tmp/exifclasses io.github.cisey.exifname.NamesCheck
```

Native build: AGP 8.7.3, Gradle 8.9 (pinned and checked), JDK17, SDK35, min SDK24. Build with `gradle -p android :app:assembleDebug :app:lintDebug`. The draft CI prints exact APK size and hash, checks packaged permissions and executes actual API35 launch/picker cancellation, and a synthetic multi-photo selection/edit/save workflow. [Run 52620887891](https://github.com/cisey/exifname/actions/runs/52620887891) passed these gates on b065da55de150693865d006051fa62f089281974: APK 41,030 bytes (SHA-256 3a891f320310a75431547917fe7ffc911756cc09631f4c83ab65ac432fb3663c). No production signing/release. APK availability requires successful build + CI; real user acceptance remains separate.

## Test evidence requirements

Fixture suite is synthetic, never real phone/user photos: GPS and artist verified present originally, XMP/IPTC/COM, thumbnail, orientation refusal, JPEG restart and malformed/extra entropy; PNG alpha/palette/16-bit/text/EXIF, profiles/unknown/animation/CRC/deflate/trailing; source hashes and exact compressed pixel payload. Independently validate staged ZIP entry names, CRC and exact stored bytes; six explicit batch failure paths leave no ZIP; destination-copy verification rejects three corruption/truncation variants. The API35 emulator genuinely selected two synthetic files, edited one filename, saved the ZIP via system picker, and independently verified actual output names/CRC/decoded pixels/known metadata removal and unchanged originals. Still outstanding: physical phone, API24/minimum/Android16 coverage, negative UI cases (duplicates, provider errors, changed source), varied screen sizes/dark theme and external independent review. Do not mark product ready until independently checked.
