from PIL import Image, PngImagePlugin
from pathlib import Path
import struct
root = Path("tests/fixtures")
root.mkdir(parents=True, exist_ok=True)
im = Image.new("RGB", (90, 50), "#86aa92")
exif = Image.Exif()
exif[274] = 6
exif[315] = "SYNTHETIC_PRIVATE_ARTIST"
exif[34853] = {1:"N",2:(1.,2.,3.),3:"E",4:(4.,5.,6.)}
p = root / "private_date.jpg"
im.save(p, exif=exif, quality=97)
raw = p.read_bytes()
def seg(marker, data):
    return b"\xff" + bytes([marker]) + struct.pack(">H", len(data) + 2) + data
p.write_bytes(raw[:2] + seg(0xe1, b"http://ns.adobe.com/xap/1.0/\0SYNTHETIC_PRIVATE_XMP") + seg(0xfe, b"SYNTHETIC_PRIVATE_COMMENT") + raw[2:])
im = Image.new("RGBA", (60, 40), (120, 130, 140, 120))
pi = PngImagePlugin.PngInfo()
pi.add_text("Author", "SYNTHETIC_PRIVATE_AUTHOR")
pi.add_text("Location", "SYNTHETIC_PRIVATE_GPS")
im.save(root / "private.png", pnginfo=pi)
