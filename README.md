# ExifName

**Clean photos. Name them your way.** A small, offline-first photo privacy and batch-naming tool. No ads, account or upload.

> **Status: web pilot + experimental native Android draft.** No native release yet. The Android draft performs strict lossless container cleaning on a limited format subset; see [native proof](docs/NATIVE_PILOT.md). The web pilot re-encodes JPEG/PNG, so JPEG quality and colour profiles can change. It leaves all originals untouched, corrects the visible orientation through the browser decoder, verifies known metadata containers in freshly generated copies, and packages accepted files into a ZIP. This is not a guarantee against hidden pixel-level or all proprietary data.

## Try the pilot

Download [web/index.html](web/index.html) and open it in a modern browser. Choose JPEG/PNG images or select the synthetic examples. Preview and edit the proposed output names, then download cleaned copies. No internet request is needed by the tool itself.

- Preserve the original stem, append a suffix, add a custom prefix with sequence, or generate random names.
- Edit each output name with a thumbnail before saving; invalid or duplicate names are blocked.
- Output originals are never overwritten or deleted.
- Explicit supported-format, size, dimension and total-output limits; failures are visible, and failed files aren't included in the ZIP.
- Light/dark themes and compact responsive interface.

## Türkçe

Fotoğraf seç, yeni adlarını önizle, temiz kopyaları indir. Siteye hiçbir fotoğraf yüklenmez. JPEG/PNG web pilotu yeniden kodlama yapar; Android taslak sürümü desteklenen dar JPEG/PNG grubunda sıkıştırılmış görüntü verisini değiştirmeden çalışır; APK dağıtımı ve gerçek cihaz testi henüz tamamlanmamıştır. Orijinal dosyalar değiştirilmez.

## Development

[Roadmap and acceptance gates](docs/ROADMAP.md) · [Latest verification](STATUS.md) · [Handoff](DEVIR.md) · [Third-party notes](THIRD_PARTY.md). Design follows the [cisey design standard](https://github.com/cisey/cisey/blob/main/DESIGN_SYSTEM.md).

All photo fixtures are synthetic. Run from the repository root:

```sh
npm install --no-save --package-lock=false playwright@1.56.1
npx playwright install chromium
python -m pip install Pillow==13.0.0
python tests/make_fixtures.py
node tests/browser-pilot.mjs
python tests/check_outputs.py
```

## License

Original project code is MIT licensed; third-party libraries and data retain their own licenses. This project is independent of ExifEraser and not endorsed by its developer.
