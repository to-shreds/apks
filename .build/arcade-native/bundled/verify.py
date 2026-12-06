#!/usr/bin/env python3
"""Static verification for both real release APKs before moving previous builds."""
import hashlib, pathlib, subprocess, sys, zipfile, struct, re
aapt=pathlib.Path(sys.argv[1]);root=pathlib.Path(sys.argv[2])
packages={"Arcade-Android-2.6.1-native-preview.apk":"com.familyarcade.platform.hybrid","Arcade-TV-1.2.0-native-preview.apk":"app.familyarcade.tv.hybrid"}
def check_elf(data,abi,lib):
    assert data[:4]==b'\x7fELF' and data[5]==1, (abi,lib)
    cls=data[4]; machine=struct.unpack_from('<H',data,18)[0]
    assert (cls,machine)==((2,183) if abi=='arm64-v8a' else (1,40)), (abi,lib,cls,machine)
    if cls==2:
        off=struct.unpack_from('<Q',data,32)[0];step,n=struct.unpack_from('<HH',data,54)
        align=[struct.unpack_from('<Q',data,off+i*step+48)[0] for i in range(n) if struct.unpack_from('<I',data,off+i*step)[0]==1]
        assert align and min(align)>=16384, (abi,lib,align)
    assert len(data)>100000
libs={}
for name,package in packages.items():
    file=root/name
    badging=subprocess.check_output([str(aapt),"dump","badging",str(file)],text=True)
    assert f"package: name='{package}'" in badging
    assert "sdkVersion:'23'" in badging
    assert "launchable-activity:" in badging
    if package.startswith("app.familyarcade.tv"):
        assert "leanback-launchable-activity:" in badging
    tree=subprocess.check_output([str(aapt),"dump","xmltree",str(file),"AndroidManifest.xml"],text=True)
    sections=re.split(r'(?m)^\s*E: (?:activity|activity-alias|provider) \(',tree)
    native=[x for x in sections if 'app.familyarcade.nativeengine.NativeActivity' in x]
    assert len(native)==1, native
    assert 'android:process' in native[0] and ':nativeemu' in native[0]
    assert re.search(r'android:exported[^\n]*0x0(?:\s|$)',native[0]), native[0]
    assert 'app.familyarcade.nativeengine.PLAY' not in tree
    assert not re.search(r'E: package[^\n]*\n\s+A: android:name[^\n]*="app.familyarcade.nativeengine"',tree)
    with zipfile.ZipFile(file) as z:
        assert z.testzip() is None
        dex=b''.join(z.read(x) for x in z.namelist() if re.fullmatch(r'classes\d*\.dex',x))
        for cls in [b'Lapp/familyarcade/nativeengine/NativeActivity;',b'Lapp/familyarcade/bridge/NativeRomBridge;',b'Lcom/swordfish/libretrodroid/GLRetroView;']:
            assert cls in dex, (name,cls)
        assert b'ENGINE_ACTIVITY' in dex and b'bundled' in dex
        assert not any(x.endswith('.apk') for x in z.namelist()), "No nested companion installer"
        assert "assets/licenses/LICENSE" in z.namelist() and "assets/licenses/LibretroDroid-GPL.txt" in z.namelist()
        for abi in ("armeabi-v7a","arm64-v8a"):
            for lib in ("liblibretrodroid.so","libmupen64plus_next_libretro_android.so"):
                data=z.read(f"lib/{abi}/{lib}")
                check_elf(data,abi,lib)
                key=abi+"/"+lib
                digest=hashlib.sha256(data).hexdigest()
                if key in libs: assert libs[key]==digest, (name,key,"different shared engine")
                libs[key]=digest
    print("PASS",name, file.stat().st_size,hashlib.sha256(file.read_bytes()).hexdigest(),flush=True)
print("PASS: same embedded native libraries on both APKs; internal non-exported emulator; no separate APK required; ARM64 16 KiB ELF alignment")
