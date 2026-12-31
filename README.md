# ExifName

**Dil / Language:** [Türkçe](#tr) | [English](#en)

---

<a id="tr"></a>

## Türkçe

**Fotoğraflarını temizle. İstediğin gibi adlandır.** Küçük, önceliği çevrimdışı kullanım olan fotoğraf gizliliği ve toplu adlandırma aracı. Reklam, hesap veya yükleme yok.

> **Durum: yalnızca web iş akışı pilotu.** Android APK ve kayıpsız yerel temizleme planlanıyor, henüz bu ana dalda sunulmuyor. Web pilotu JPEG/PNG'yi yeniden kodladığı için JPEG kalitesi ve renk profilleri değişebilir. Tüm orijinallere dokunmaz, tarayıcı çözücüsüyle görünür yönü düzeltir, yeni oluşturulan kopyalardaki bilinen üst veri kapsayıcılarını doğrular ve kabul edilen dosyaları ZIP olarak paketler. Bu, gizli piksel düzeyindeki veya tüm üreticiye özel verilerin kaldırıldığına dair garanti değildir.

### Pilotu dene

[web/index.html](web/index.html) dosyasını indirip modern bir tarayıcıda aç. JPEG/PNG görselleri veya yapay örnekleri seç. Önerilen çıktı adlarını önizle ve düzenle, sonra temiz kopyaları indir. Aracın kendisi internet isteği gerektirmez.

- Özgün dosya adının kökünü koru, bir son ek ekle, sıra numarasıyla özel ön ek ekle veya rastgele ad oluştur.
- Kaydetmeden önce her çıktı adını küçük resmiyle düzenle; geçersiz ya da yinelenen adlar engellenir.
- Özgün dosyaların üzerine hiçbir zaman yazılmaz ve dosyalar silinmez.
- Desteklenen biçim, boyut, çözünürlük ve toplam çıktı sınırları açıkça belirtilir; hatalar görünür, başarısız dosyalar ZIP'e dahil edilmez.
- Açık/koyu tema ve kompakt, farklı ekranlara uyumlu arayüz.

### Geliştirme

[Yol haritası ve kabul koşulları](docs/ROADMAP.md) · [Son doğrulama](STATUS.md) · [Devir](DEVIR.md) · [Üçüncü taraf notları](THIRD_PARTY.md). Tasarım [cisey tasarım standardına](https://github.com/cisey/cisey/blob/main/DESIGN_SYSTEM.md) uygun.

Tüm test fotoğrafları yapaydır. Depo kökünde çalıştır:

```sh
npm install --no-save --package-lock=false playwright@1.56.1
npx playwright install chromium
python -m pip install Pillow==13.0.0
python tests/make_fixtures.py
node tests/browser-pilot.mjs
python tests/check_outputs.py
```

### Lisans

Özgün proje kodu MIT lisanslıdır; üçüncü taraf kütüphaneler ve veriler kendi lisanslarına tabidir. Bu proje ExifEraser'dan bağımsızdır, geliştiricisi tarafından desteklenmemiştir.

---

<a id="en"></a>

## English

**Clean photos. Name them your way.** A small, offline-first photo privacy and batch-naming tool. No ads, account or upload.

> **Status: web workflow pilot only.** Android APK and lossless native cleaning are planned, not available on this main branch yet. The web pilot re-encodes JPEG/PNG, so JPEG quality and colour profiles can change. It leaves all originals untouched, corrects the visible orientation through the browser decoder, verifies known metadata containers in freshly generated copies, and packages accepted files into a ZIP. This is not a guarantee against hidden pixel-level or all proprietary data.

### Try the pilot

Download [web/index.html](web/index.html) and open it in a modern browser. Choose JPEG/PNG images or select the synthetic examples. Preview and edit the proposed output names, then download cleaned copies. No internet request is needed by the tool itself.

- Preserve the original stem, append a suffix, add a custom prefix with sequence, or generate random names.
- Edit each output name with a thumbnail before saving; invalid or duplicate names are blocked.
- Output originals are never overwritten or deleted.
- Explicit supported-format, size, dimension and total-output limits; failures are visible, and failed files aren't included in the ZIP.
- Light/dark themes and compact responsive interface.

### Development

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

### License

Original project code is MIT licensed; third-party libraries and data retain their own licenses. This project is independent of ExifEraser and not endorsed by its developer.
