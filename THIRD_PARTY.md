# Third-party notes

- [ExifEraser](https://github.com/Tommy-Geenexus/exif-eraser) MIT licensed upstream at d4db3783adcc879039d8747afba706fd5932d811 inspected for competitive scope and lead; no source copied into this prototype.
- [EXIF Remove](https://github.com/jakobkreft/exif-remove) and [MetaStrip](https://github.com/swmpi/metastrip) are GPL projects examined for feature comparison, not imported.
- [exif-interface-extended](https://github.com/Tommy-Geenexus/exif-interface-extended) is only a candidate for native proof; before taking any source/dependency, inspect exact upstream license, artifact and notices.
- Playwright and Pillow are development/test dependencies, not included in the web runtime. Browser platform uses built-in Web APIs only. All example images and fixtures created specifically as synthetic test data.

- Native draft uses only Android SDK/JDK standard libraries. No runtime library or source from exif-interface-extended/ExifEraser is imported. A bounded original parser was chosen for this first proof so support/deny rules are explicit; broad-format support is still open.
- Android Gradle Plugin 8.7.3, Gradle 8.9 (binary SHA-256 verified against [official distribution checksums](https://gradle.org/release-checksums/)), JDK 17, Android SDK 35 are build/test tools, not shipped application libraries. [Official AGP/Gradle compatibility](https://developer.android.com/build/releases/about-agp).
