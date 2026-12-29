#!/usr/bin/env python3
"""Real Android SAF selection, naming, ZIP save and independent synthetic evidence."""
import hashlib, io, re, subprocess, time, xml.etree.ElementTree as ET, zipfile
from pathlib import Path
from PIL import Image, PngImagePlugin

PKG='io.github.cisey.exifname'
QA=Path('native-qa');QA.mkdir(exist_ok=True)
FILES=QA/'fixtures';FILES.mkdir(exist_ok=True)
jpg=FILES/'ExifName_A.jpg';png=FILES/'ExifName_B.png'
exif=Image.Exif();exif[274]=1;exif[315]='SYNTHETIC_PRIVATE_ARTIST';exif[34853]={1:'N',2:(1.,2.,3.),3:'E',4:(4.,5.,6.)}
Image.new('RGB',(17,19),(90,120,150)).save(jpg,exif=exif,quality=91)
pnginfo=PngImagePlugin.PngInfo();pnginfo.add_text('Author','SYNTHETIC_PRIVATE_AUTHOR')
Image.new('RGBA',(23,13),(123,45,67,120)).save(png,pnginfo=pnginfo)
sources={'jpg':jpg,'png':png}

def adb(*args):
    return subprocess.run(['adb',*args],check=True,capture_output=True,text=True).stdout

def dump():
    adb('shell','uiautomator','dump','/sdcard/exifname-e2e.xml')
    return ET.fromstring(adb('shell','cat','/sdcard/exifname-e2e.xml'))

def screenshot(name):
    with (QA/name).open('wb') as f:subprocess.run(['adb','exec-out','screencap','-p'],check=True,stdout=f)

def getnode(*labels,timeout=25,scroll=False):
    wanted={s.casefold() for s in labels};deadline=time.monotonic()+timeout
    while time.monotonic()<deadline:
        tree=dump()
        for node in tree.iter('node'):
            text=node.get('text','').casefold();desc=node.get('content-desc','').casefold()
            if wanted.intersection({text,desc}) or any(desc.startswith(label+', ') for label in wanted):
                return node
        if scroll:
            # Scroll within the actual app; no hardcoded tap coordinates on controls.
            width,height=map(int,re.findall(r'(\d+)x(\d+)',adb('shell','wm','size'))[-1])
            adb('shell','input','swipe',str(width//2),str(height*3//4),str(width//2),str(height//3),'280')
        time.sleep(.6)
    screenshot('e2e-failure.png')
    failure_ui=dump();(QA/'e2e-failure.xml').write_text(ET.tostring(failure_ui,encoding='unicode'))
    print('Synthetic test UI labels:',[(n.get('text'),n.get('content-desc'),n.get('enabled')) for n in failure_ui.iter('node') if n.get('text') or n.get('content-desc')])
    raise AssertionError('Not found: '+str(labels))

def center(node):
    x1,y1,x2,y2=map(int,re.findall(r'\d+',node.get('bounds')))
    return str((x1+x2)//2),str((y1+y2)//2)
def tap(node):adb('shell','input','tap',*center(node))
def longpress(node):
    x,y=center(node);adb('shell','input','swipe',x,y,x,y,'1000')
def focus_is_documents():
    return 'documentsui' in adb('shell','dumpsys','window').lower().split('mcurrentfocus=')[-1].splitlines()[0]
def wait_documents():
    for _ in range(30):
        if focus_is_documents():return
        time.sleep(1)
    screenshot('e2e-picker-failure.png');raise AssertionError('SAF picker not focused')

for src in sources.values():
    dest='/sdcard/Download/'+src.name
    adb('push',str(src),dest)
    adb('shell','am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file://'+dest)

adb('shell','am','force-stop',PKG)
adb('shell','am','start','-W','-n',PKG+'/.MainActivity')
tap(getnode('Choose photos'))
wait_documents()
# Fresh system picker may start in Recent. Navigate to Downloads explicitly.
tap(getnode('Show roots','Open navigation drawer','Open navigation menu'))
tap(getnode('Downloads','Download'))
longpress(getnode(jpg.name))
tap(getnode(png.name))
tap(getnode('Open','Select','Select files','Done'))
getnode('Choose photos')
# Fill prefix and apply sequence; names are rendered as editable fields.
for _ in range(30):
    prefix=getnode('Custom prefix (e.g. trip)')
    if prefix.get('enabled')=='true':break
    time.sleep(1)
else:raise AssertionError('Selection did not finish')
tap(prefix)
adb('shell','input','text','Trip')
adb('shell','input','keyevent','4') # hide keyboard
tap(getnode('Prefix + sequence'))
# Check manual override through visible edit field.
field=getnode('Trip_001',scroll=True)
tap(field);adb('shell','input','keyevent','123')
for _ in 'Trip_001':adb('shell','input','keyevent','67')
adb('shell','input','text','Manual')
adb('shell','input','keyevent','4')
getnode('Manual')
screenshot('android-selected-names.png')
tap(getnode('Verify and save ZIP',scroll=True))
wait_documents()
# Explicitly choose Downloads, regardless of the provider's default folder.
tap(getnode('Show roots','Open navigation drawer','Open navigation menu'))
tap(getnode('Downloads','Download'))
tap(getnode('Save','Create'))
getnode('Verified ZIP saved. Originals unchanged.',scroll=True)
archive=QA/'ExifName-clean.zip'
adb('pull','/sdcard/Download/ExifName-clean.zip',str(archive))
with zipfile.ZipFile(archive) as z:
    assert z.testzip() is None and len(z.namelist())==2,z.namelist()
    assert {Path(n).stem for n in z.namelist()}=={'Manual','Trip_002'},z.namelist()
    assert {Path(n).suffix for n in z.namelist()}=={'.jpg','.png'}
    for n in z.namelist():
        ext=Path(n).suffix[1:]
        before=Image.open(sources[ext]).convert('RGBA')
        clean=z.read(n)
        after=Image.open(io.BytesIO(clean))
        assert before.tobytes()==after.convert('RGBA').tobytes()
        assert not after.getexif() and 'SYNTHETIC_PRIVATE' not in str(after.info)
        assert b'SYNTHETIC_PRIVATE' not in clean
        original_hash=hashlib.sha256(sources[ext].read_bytes()).hexdigest()
        remote_hash=adb('shell','sha256sum','/sdcard/Download/'+sources[ext].name).split()[0]
        assert original_hash==remote_hash
screenshot('android-saved.png')
print('PASS Android API35 end-to-end: real SAF multi-select, prefix/sequence, manual filename edit, ZIP destination, exact names, independent CRC/decoded pixels/known metadata removal, originals unchanged')
