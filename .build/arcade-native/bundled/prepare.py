#!/usr/bin/env python3
"""Create two self-contained Android apps from the existing verified wrappers.
The original standalone preview sources are retained for reproducibility.
"""
from pathlib import Path
import shutil, subprocess, sys, hashlib, zipfile, re, xml.etree.ElementTree as ET
base=Path(__file__).resolve().parent.parent
phone_source=Path(sys.argv[1]).resolve()
tv_source=Path(sys.argv[2]).resolve()
old_engine=Path(sys.argv[3]).resolve()
core_dir=Path(sys.argv[4]).resolve()
output=Path(sys.argv[5]).resolve()
assert not output.exists(), "Refuse to reuse an existing build directory"
output.mkdir(parents=True)
def replace(s,a,b):
    if s.count(a)!=1: raise RuntimeError(f"Expected one source anchor {a[:100]!r}; found {s.count(a)}")
    return s.replace(a,b,1)
def patch_text(p,a,b):
    p.write_text(replace(p.read_text(),a,b))
def sha(data): return hashlib.sha256(data).hexdigest()
assert sha(old_engine.read_bytes())=="3aa327879f177e0ff0f34816b2da171aab98f72f05e42a7e14b33988d0629c88"
# Preserve the previous native engine's upstream notices, and replace the aggregate-specific notice.
with zipfile.ZipFile(old_engine) as z:
    assert z.testzip() is None
    licenses={i.filename:z.read(i) for i in z.infolist() if i.filename.startswith("assets/licenses/") and not i.is_dir()}
    assert "assets/licenses/LibretroDroid-GPL.txt" in licenses and "assets/licenses/LICENSE" in licenses
work=output/"wrapper-sources"
shutil.copytree(phone_source,work/"phone")
shutil.copytree(tv_source,work/"tv")
subprocess.run([sys.executable,str(base/"patch-wrappers.py"),str(work/"phone"),str(work/"tv")],check=True)
gradle_base=base/"engine"
for name in ("build.gradle","gradle.properties"):
    shutil.copyfile(gradle_base/name,output/name)
settings=replace((gradle_base/"settings.gradle").read_text(),"rootProject.name='ArcadeNativeEngine'\ninclude ':app'","rootProject.name='ArcadeBundled'\ninclude ':phone', ':tv'")
(output/"settings.gradle").write_text(settings)
android="http://schemas.android.com/apk/res/android"
ET.register_namespace("android",android)
A="{"+android+"}"
variants=[
    ("phone","com.familyarcade.platform","com.familyarcade.platform.nativepreview","com.familyarcade.platform.hybrid",2026120602,"2.6.1-native-preview","Arcade (Native Preview)",35,work/"phone/app/src/main",work/"phone/app/src/main/java"),
    ("tv","app.familyarcade.tv","app.familyarcade.tv.nativepreview","app.familyarcade.tv.hybrid",3,"1.2.0-native-preview","Arcade TV (Native Preview)",33,work/"tv",work/"tv/src")
]
for module,namespace,old_package,package,code,version,label,target,source,java in variants:
    project=output/module
    main=project/"src/main"
    main.mkdir(parents=True)
    shutil.copytree(java,main/"java")
    shutil.copytree(source/"res",main/"res")
    bridge=main/"java/app/familyarcade/bridge/NativeRomBridge.java"
    s=bridge.read_text()
    s=replace(s,'public static final String ENGINE="app.familyarcade.nativeengine";','public static final String ENGINE_ACTIVITY="app.familyarcade.nativeengine.NativeActivity";')
    s=replace(s,'new Intent("app.familyarcade.nativeengine.PLAY").setClassName(ENGINE,ENGINE+".NativeActivity")','new Intent("app.familyarcade.nativeengine.PLAY").setClassName(owner.getPackageName(),ENGINE_ACTIVITY)')
    s=replace(s,'return abi&&owner.getPackageManager().resolveActivity(intent(),0)!=null;','return abi&&owner.getPackageManager().resolveActivity(intent(),0)!=null&&new File(owner.getApplicationInfo().nativeLibraryDir,"libmupen64plus_next_libretro_android.so").isFile()&&new File(owner.getApplicationInfo().nativeLibraryDir,"liblibretrodroid.so").isFile();')
    s=replace(s,'@JavascriptInterface public boolean available(String key){','@JavascriptInterface public boolean bundled(String key){return authorized(key);}\n @JavascriptInterface public boolean available(String key){')
    s=replace(s,'.setDataAndType(uri,"application/octet-stream").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("ROM",uri));','.setDataAndType(uri,"application/octet-stream");')
    s=replace(s,'result==Activity.RESULT_CANCELED?"cancelled":"failed"','result==Activity.RESULT_FIRST_USER+1?"cancelled":"failed"')
    bridge.write_text(s)
    engine_java=main/"java/app/familyarcade/nativeengine"
    shutil.copytree(gradle_base/"app/src/main/java/app/familyarcade/nativeengine",engine_java)
    act=engine_java/"NativeActivity.kt"
    s=act.read_text()
    s=replace(s,'if(callingPackage !in setOf("com.familyarcade.platform","com.familyarcade.platform.nativepreview","app.familyarcade.tv","app.familyarcade.tv.nativepreview")||intent.data?.scheme!="content"){finish();return}', 'if(callingPackage!=packageName||intent.data?.scheme!="content"||intent.data?.authority!=packageName+".native-rom"){setResult(Activity.RESULT_FIRST_USER);finish();return}')
    s=replace(s,'}else welcome()','}else {setResult(Activity.RESULT_FIRST_USER);finish()}')
    s=replace(s,'override fun onBackPressed(){if(ready)openMenu()else finish()}','override fun onBackPressed(){if(ready)openMenu()else {setResult(Activity.RESULT_FIRST_USER+1);finish()}}')
    act.write_text(s)
    if module=="phone":
        provider=main/"java/com/familyarcade/platform/ApkUpdateProvider.java"
        patch_text(provider,old_package+".apkupdate",package+".apkupdate")
    root=ET.fromstring((source/"AndroidManifest.xml").read_text())
    assert root.get("package")==old_package
    for key in ("package",A+"versionCode",A+"versionName"):
        root.attrib.pop(key,None)
    for el in root.findall("uses-sdk"): root.remove(el)
    for queries in root.findall("queries"):
        for el in queries.findall("package"):
            if el.get(A+"name")=="app.familyarcade.nativeengine": queries.remove(el)
        if not list(queries): root.remove(queries)
    app=root.find("application")
    app.set(A+"label",label)
    app.set(A+"extractNativeLibs","true")
    for provider in app.findall("provider"):
        auth=provider.get(A+"authorities","")
        if auth.startswith(old_package+"."): provider.set(A+"authorities",package+auth[len(old_package):])
        if provider.get(A+"name")=="app.familyarcade.bridge.RomShareProvider":
            provider.set(A+"grantUriPermissions","false")
            assert provider.get(A+"exported")=="false"
    # Same APK/UID, distinct native process for crash isolation, no exported activity or second launcher.
    ET.SubElement(app,"activity",{A+"name":"app.familyarcade.nativeengine.NativeActivity",A+"exported":"false",A+"process":":nativeemu",A+"screenOrientation":"landscape",A+"configChanges":"keyboard|keyboardHidden|orientation|screenSize|screenLayout|uiMode",A+"theme":"@android:style/Theme.Material.NoActionBar",A+"hardwareAccelerated":"true"})
    ET.SubElement(root,"uses-feature",{A+"glEsVersion":"0x00030000",A+"required":"false"})
    ET.ElementTree(root).write(main/"AndroidManifest.xml",encoding="utf-8",xml_declaration=True)
    build=(gradle_base/"app/build.gradle").read_text()
    build=replace(build,"namespace 'app.familyarcade.nativeengine'",f"namespace '{namespace}'")
    build=replace(build,"applicationId 'app.familyarcade.nativeengine'; minSdk 23; targetSdk 33; versionCode 1; versionName '0.1.0'",f"applicationId '{package}'; minSdk 23; targetSdk {target}; versionCode {code}; versionName '{version}'")
    (project/"build.gradle").write_text(build)
    for abi in ("armeabi-v7a","arm64-v8a"):
        dest=main/"jniLibs"/abi
        dest.mkdir(parents=True)
        core=core_dir/abi/"libretro.so"
        assert core.is_file() and core.stat().st_size>1_000_000
        shutil.copyfile(core,dest/"libmupen64plus_next_libretro_android.so")
    for path,data in licenses.items():
        if path.endswith("LICENSE-NOTICE.md"): continue
        dest=main/path
        dest.parent.mkdir(parents=True,exist_ok=True)
        dest.write_bytes(data)
    (main/"assets/licenses/LICENSE-NOTICE.md").write_text((base/"bundled/LICENSE-NOTICE.md").read_text())
    print("Prepared",package,"native process",code,version)
print("PASS: two apps with internal native Activity, shared ROM bridge, ARM cores, no external package dependency")
