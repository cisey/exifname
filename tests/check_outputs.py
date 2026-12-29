from PIL import Image
from io import BytesIO
import zipfile
with zipfile.ZipFile("test-results/test-output.zip") as z:
    assert z.testzip() is None
    assert set(z.namelist()) == {"Gezi_001.jpg", "Ankara.png"}
    for name in z.namelist():
        raw = z.read(name)
        im = Image.open(BytesIO(raw))
        im.load()
        assert b"SYNTHETIC_PRIVATE" not in raw
        assert not im.getexif()
        assert not any(k in im.info for k in ("exif", "xmp", "icc_profile", "comment", "Author", "Location"))
        assert im.size == ((50, 90) if name.endswith(".jpg") else (60, 40))
        if name.endswith(".png"):
            assert im.mode == "RGBA" and im.getpixel((0, 0))[3] == 120
        print(name, im.size, im.mode, "known synthetic metadata absent")
print("ZIP CRC, names, orientation and PNG alpha verified.")
