#!/usr/bin/env python3
"""Actual picker launch and cancellation on a fresh Android emulator. No real photos."""
import re, subprocess, time, xml.etree.ElementTree as ET
from pathlib import Path

def adb(*args):
    return subprocess.run(['adb',*args],check=True,capture_output=True,text=True).stdout

def ui():
    adb('shell','uiautomator','dump','/sdcard/exifname-ui.xml')
    raw=adb('shell','cat','/sdcard/exifname-ui.xml')
    return ET.fromstring(raw)

def find(text,timeout=30):
    deadline=time.monotonic()+timeout
    while time.monotonic()<deadline:
        root=ui()
        for n in root.iter('node'):
            if n.get('text','') == text or n.get('content-desc','') == text:
                return n
        time.sleep(1)
    raise AssertionError('Not found: '+text)

def tap(node):
    x1,y1,x2,y2=map(int,re.findall(r'\d+',node.get('bounds')))
    adb('shell','input','tap',str((x1+x2)//2),str((y1+y2)//2))

def still_in_app():
    return 'io.github.cisey.exifname' in adb('shell','dumpsys','activity','activities').split('topResumedActivity=')[-1].splitlines()[0]

adb('shell','am','start','-W','-n','io.github.cisey.exifname/.MainActivity')
find('ExifName');choose=find('Choose photos')
assert choose.get('enabled')=='true'
tap(choose)
deadline=time.monotonic()+40
seen=False
while time.monotonic()<deadline:
    text=adb('shell','dumpsys','activity','activities')
    if 'documentsui' in text.split('topResumedActivity=')[-1].splitlines()[0].lower():
        seen=True;break
    time.sleep(1)
assert seen, 'System SAF picker did not open'
adb('shell','input','keyevent','4')
find('Choose photos')
assert still_in_app(), 'App did not resume on cancellation'
print('Actual Android app launch, SAF picker invocation and cancellation: PASS')
# Save screenshot only of synthetic, empty app.
Path('native-qa').mkdir(exist_ok=True)
with open('native-qa/android-smoke.png','wb') as file:
    subprocess.run(['adb','exec-out','screencap','-p'],check=True,stdout=file)
