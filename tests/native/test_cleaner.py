#!/usr/bin/env python3
"""Independent synthetic JPEG/PNG fixture/decoded-raster regression tests."""
import argparse, hashlib, io, os, struct, subprocess, tempfile, zlib, zipfile
from pathlib import Path
from PIL import Image, ImageCms, PngImagePlugin

root=Path(__file__).resolve().parents[2]
src=root/'android/app/src/main/java/io/github/cisey/exifname/Cleaner.java'
parser=argparse.ArgumentParser()
parser.add_argument('--classes',help='Optional javac output; otherwise JDK source launcher')
args=parser.parse_args()
command=['java','-cp',args.classes,'io.github.cisey.exifname.Cleaner'] if args.classes else ['java',str(src)]

def encode(image,fmt,**kw):
    f=io.BytesIO();image.save(f,format=fmt,**kw);return f.getvalue()

def app(marker,payload):
    return bytes([255,marker])+struct.pack('>H',len(payload)+2)+payload

def insert_jpeg(data,*segments):
    return data[:2]+b''.join(segments)+data[2:]

def pngchunk(kind,payload):
    b=kind+payload
    return struct.pack('>I',len(payload))+b+struct.pack('>I',zlib.crc32(b))

def png_chunks(data):
    i=8; result=[]
    while i<len(data):
        size=struct.unpack_from('>I',data,i)[0]
        result.append((data[i+4:i+8],data[i+8:i+8+size]))
        i+=12+size
    return result

def jpeg_scan(data):
    p=2; prepared=[]
    while p<len(data):
        marker=data[p+1]
        size=struct.unpack_from('>H',data,p+2)[0]
        end=p+2+size
        if marker==0xda: return data[p:]
        if marker not in range(0xe0,0xf0) and marker!=0xfe:
            prepared.append(data[p:end])
        p=end
    raise AssertionError('missing scan')

def exif_bytes(orientation=1):
    # IFD0 Orientation, Artist and GPS pointer; GPS directory stores coordinates.
    # All offsets relative to TIFF header, little endian.
    pack=lambda fmt,*vals:struct.pack('<'+fmt,*vals)
    artist=b'Synthetic Artist\0'
    gps_off=8+2+3*12+4
    artist_off=gps_off+2+4*12+4
    lat_off=artist_off+len(artist)
    lon_off=lat_off+24
    def entry(tag,typ,count,value): return pack('HHI',tag,typ,count)+value
    tiff=b'II'+pack('HI',42,8)+pack('H',3)
    tiff+=entry(274,3,1,pack('HH',orientation,0))
    tiff+=entry(315,2,len(artist),pack('I',artist_off))
    tiff+=entry(34853,4,1,pack('I',gps_off))+pack('I',0)
    tiff+=pack('H',4)
    tiff+=entry(1,2,2,b'N\0\0\0')+entry(2,5,3,pack('I',lat_off))
    tiff+=entry(3,2,2,b'E\0\0\0')+entry(4,5,3,pack('I',lon_off))+pack('I',0)
    tiff+=artist+pack('IIIIII',37,1,1,1,2,1)+pack('IIIIII',38,1,3,1,4,1)
    return b'Exif\0\0'+tiff

rgb=Image.new('RGB',(29,19))
rgb.putdata([(x*17%256,y*23%256,(x+y)*31%256) for y in range(19) for x in range(29)])
rgba=rgb.convert('RGBA'); rgba.putalpha(Image.frombytes('L',rgba.size,bytes((i*17)%256 for i in range(29*19))))
plain=encode(rgb,'JPEG',quality=82)
assert plain[2:4]==b'\xff\xe0'
icc=ImageCms.ImageCmsProfile(ImageCms.createProfile('sRGB')).tobytes()
tiff=exif_bytes()
gps=Image.open(io.BytesIO(insert_jpeg(plain,app(0xe1,tiff)))).getexif()
assert gps[315]=='Synthetic Artist' and gps.get_ifd(34853)[1]=='N' and gps[274]==1
meta=insert_jpeg(plain,app(0xe1,tiff),
    app(0xe1,b'http://ns.adobe.com/xap/1.0/\0<x:xmpmeta>Private XMP</x:xmpmeta>'),
    app(0xed,b'Photoshop 3.0\0' + b'8BIM' + struct.pack('>H',0x0404)+b'\0\0'+struct.pack('>I',8)+b'IPTCnote'),
    app(0xfe,b'Private COMMENT'))
# add embedded raw RGB thumbnail to a valid JFIF segment
length=struct.unpack_from('>H',plain,4)[0];jfif=plain[6:4+length]
thumbnail=plain[:2]+app(0xe0,jfif[:12]+bytes([1,1,12,34,56]))+plain[4+length:]
png_info=PngImagePlugin.PngInfo()
png_info.add_text('Author','Synthetic Artist')
png_info.add_text('Location','Hidden place',zip=True)
png_info.add_itxt('XML:com.adobe.xmp','Private XMP')
png_info.add(b'sRGB',b'\0')
png=encode(rgba,'PNG',pnginfo=png_info,exif=tiff)
palette=rgba.convert('P',palette=Image.Palette.ADAPTIVE,colors=16)
palette_png=encode(palette,'PNG',transparency=bytes(range(16)),bits=4)
gray16=Image.frombytes('I;16',(7,5),bytes(range(70)))
gray16_png=encode(gray16,'PNG')
plain_png=encode(rgba,'PNG')
def replace_chunk(raw,type,payload):
    return raw[:8]+b''.join(pngchunk(t,payload if t==type else p) for t,p in png_chunks(raw))
def append_before_iend(raw,kind,payload):
    return raw[:-12]+pngchunk(kind,payload)+raw[-12:]

passed=0
with tempfile.TemporaryDirectory() as temp:
    temp=Path(temp)
    def run(label,raw,success,kind=None):
        global passed
        source=temp/(label+'.source')
        dest=temp/(label+'.clean')
        source.write_bytes(raw); before=hashlib.sha256(raw).digest()
        proc=subprocess.run(command+[str(source),str(dest)],text=True,capture_output=True)
        if success:
            assert proc.returncode==0,(label,proc.stderr)
            clean=dest.read_bytes()
            expected=Image.open(io.BytesIO(raw)).convert('RGBA')
            actual=Image.open(io.BytesIO(clean)).convert('RGBA')
            assert actual.size==expected.size and actual.tobytes()==expected.tobytes(),label
            if kind=='jpeg':
                assert jpeg_scan(clean)==jpeg_scan(raw),label
                assert not Image.open(io.BytesIO(clean)).getexif(),label
                for token in (b'Exif\0\0',b'Synthetic Artist',b'Private XMP',b'IPTCnote',b'Private COMMENT'):
                    assert token not in clean,label
                assert set(Image.open(io.BytesIO(clean)).info).isdisjoint({'comment','exif','xmp','photoshop','icc_profile'}),label
                if label=='jfif_thumbnail':
                    assert clean[18:20]==b'\0\0' and len(raw)-len(clean)==3,label
            else:
                orig_payload=[p for t,p in png_chunks(raw) if t==b'IDAT']
                clean_payload=[p for t,p in png_chunks(clean) if t==b'IDAT']
                assert clean_payload==orig_payload,label
                assert not ({b'eXIf',b'zTXt',b'iTXt',b'tEXt',b'tIME'}&{t for t,_ in png_chunks(clean)}),label
        else:
            assert proc.returncode!=0 and 'Cleaner$Unsafe' in proc.stderr and not dest.exists(),(label,proc.stdout,proc.stderr)
        assert hashlib.sha256(source.read_bytes()).digest()==before,label
        print('PASS',label)
        passed+=1

    run('jpeg_gps_artist_xmp_iptc_comment',meta,True,'jpeg')
    run('jfif_thumbnail',thumbnail,True,'jpeg')
    run('jpeg_unknown_photoshop_profile',insert_jpeg(plain,app(0xed,
        b'Photoshop 3.0\0' + b'8BIM' + struct.pack('>H',0x040f)+b'\0\0'+struct.pack('>I',4)+b'ICCP')),False)
    run('jpeg_grayscale',encode(rgb.convert('L'),'JPEG'),True,'jpeg')
    run('jpeg_444',encode(rgb,'JPEG',subsampling=0),True,'jpeg')
    run('jpeg_restart',encode(rgb.resize((140,100)),'JPEG',restart_marker_blocks=3),True,'jpeg')
    run('jpeg_orientation6',insert_jpeg(plain,app(0xe1,exif_bytes(6))),False)
    run('jpeg_icc',encode(rgb,'JPEG',icc_profile=icc),False)
    run('jpeg_progressive',encode(rgb,'JPEG',progressive=True),False)
    run('jpeg_unknown_app',insert_jpeg(plain,app(0xef,b'unknown')),False)
    run('jpeg_xmp_orientation',insert_jpeg(plain,app(0xe1,b'http://ns.adobe.com/xap/1.0/\0<tiff:Orientation>6')),False)
    run('jpeg_hdr_xmp',insert_jpeg(plain,app(0xe1,b'http://ns.adobe.com/xap/1.0/\0<hdrgm:GainMap>')),False)
    run('jpeg_motion_trailing',plain+b'mp4',False)
    run('jpeg_entropy_trailing',plain[:-2]+b'PRIVATE'+plain[-2:],False)
    run('jpeg_truncated_entropy',plain[:-12]+plain[-2:],False)
    run('jpeg_malformed_tiff',insert_jpeg(plain,app(0xe1,b'Exif\0\0broken')),False)
    run('jpeg_duplicate_exif',insert_jpeg(plain,app(0xe1,tiff),app(0xe1,tiff)),False)
    run('png_alpha_text_exif_srgb',png,True,'png')
    run('png_palette_trns',palette_png,True,'png')
    bad_palette=b'\x89PNG\r\n\x1a\n'+pngchunk(b'IHDR',struct.pack('>IIBBBBB',1,1,8,3,0,0,0)) + \
        pngchunk(b'PLTE',b'\0\0\0')+pngchunk(b'IDAT',zlib.compress(b'\0\x01'))+pngchunk(b'IEND',b'')
    run('png_palette_index_oob',bad_palette,False)
    run('png_gray16',gray16_png,True,'png')
    run('png_orientation6',append_before_iend(plain_png,b'eXIf',exif_bytes(6)[6:]),False)
    run('png_icc',encode(rgba,'PNG',icc_profile=icc),False)
    run('png_animation',append_before_iend(plain_png,b'acTL',struct.pack('>II',1,0)),False)
    run('png_unknown',append_before_iend(plain_png,b'ruSt',b'private'),False)
    run('png_trailing',plain_png+b'private',False)
    run('png_crc',plain_png[:-1]+bytes([plain_png[-1]^1]),False)
    run('png_truncated',plain_png[:-1],False)
    run('png_bad_deflate',replace_chunk(plain_png,b'IDAT',b'bad zlib'),False)
    run('png_extra_deflate',replace_chunk(plain_png,b'IDAT',dict(png_chunks(plain_png))[b'IDAT']+b'private'),False)
    ihdr=dict(png_chunks(plain_png))[b'IHDR']
    run('png_interlace',replace_chunk(plain_png,b'IHDR',ihdr[:-1]+b'\x01'),False)
    run('png_huge',replace_chunk(plain_png,b'IHDR',struct.pack('>II',10000,10000)+ihdr[8:]),False)
    run('unknown_gif',b'GIF89a'+b'fake image',False)
    # Same Batch class invoked by the Android Activity; use actual staged ZIP,
    # then verify independently with Python zipfile and Pillow.
    batch_dir=temp/'batch';batch_dir.mkdir()
    if args.classes:
        batch_cmd=['java','-cp',args.classes,'io.github.cisey.exifname.BatchCheck']
    else:
        # Java 17/21 source-file launcher is single-file, so join the exact four
        # source classes without package/import duplication. CI uses javac originals.
        paths=[root/'tests/native/BatchCheck.java',src,src.with_name('Names.java'),src.with_name('Batch.java')]
        imports=set();bodies=[]
        for path in paths:
            lines=path.read_text().splitlines()
            imports.update(line for line in lines if line.startswith('import '))
            body='\n'.join(line for line in lines if not line.startswith(('import ','package ')))
            bodies.append(body.replace('public final class Cleaner','final class Cleaner'))
        bundle=temp/'BatchCheck.java';bundle.write_text('\n'.join(sorted(imports)+bodies))
        batch_cmd=['java',str(bundle)]
    result=subprocess.run(batch_cmd+[str(batch_dir),str(temp/'jpeg_gps_artist_xmp_iptc_comment.source'),
        str(temp/'png_alpha_text_exif_srgb.source'),str(temp/'jpeg_truncated_entropy.source')],capture_output=True,text=True)
    assert result.returncode==0,result.stderr
    archive=Path(result.stdout.strip())
    with zipfile.ZipFile(archive) as z:
        assert z.testzip() is None and z.namelist()==['Trip_001.jpg','Özel_002.png']
        assert z.read('Trip_001.jpg')==(temp/'jpeg_gps_artist_xmp_iptc_comment.clean').read_bytes()
        assert z.read('Özel_002.png')==(temp/'png_alpha_text_exif_srgb.clean').read_bytes()
    print('PASS batch ZIP (exact files, CRC, all-or-nothing failure cleanup, changed source rejection)')

print(f'{passed} synthetic cases passed: compressed payload, decoded pixels, metadata removal, rejection, original preservation.')
