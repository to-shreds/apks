from pathlib import Path
import shutil, sys
base=Path(__file__).resolve().parent
phone=Path(sys.argv[1])
tv=Path(sys.argv[2])
def replace(s,a,b):
    if s.count(a)!=1: raise RuntimeError(f'Unexpected source anchor: {a[:90]} ({s.count(a)})')
    return s.replace(a,b,1)
def common(root, java, manifest, package):
    target=java/'app/familyarcade/bridge'
    target.mkdir(parents=True,exist_ok=True)
    for source in (base/'shared').glob('*.java'): shutil.copyfile(source,target/source.name)
    s=manifest.read_text()
    s=replace(s,'<application','<application')
    provider=f'<provider android:name="app.familyarcade.bridge.RomShareProvider" android:authorities="{package}.native-rom" android:exported="false" android:grantUriPermissions="true"/>'
    s=replace(s,'</application>',provider+'\n</application>')
    if '<queries>' in s: s=replace(s,'<queries>','<queries><package android:name="app.familyarcade.nativeengine"/>')
    else: s=replace(s,'<application','<queries><package android:name="app.familyarcade.nativeengine"/></queries>\n <application')
    manifest.write_text(s)
p=phone/'app/src/main'
manifest=p/'AndroidManifest.xml'
s=manifest.read_text()
s=replace(s,'package="com.familyarcade.platform"','package="com.familyarcade.platform.nativepreview"')
s=replace(s,'android:versionCode="2026112901" android:versionName="2.5.0"','android:versionCode="2026120601" android:versionName="2.6.0-native-preview"')
s=s.replace('android:name=".','android:name="com.familyarcade.platform.')
s=replace(s,'android:authorities="com.familyarcade.platform.apkupdate"','android:authorities="com.familyarcade.platform.nativepreview.apkupdate"')
s=replace(s,'android:label="@string/app_name"','android:label="Arcade Native Preview"')
manifest.write_text(s)
java=p/'java'
f=java/'com/familyarcade/platform/MainActivity.java'
s=f.read_text()
s=replace(s,'private volatile WebView webView;','private volatile WebView webView;\n    private app.familyarcade.bridge.NativeRomBridge nativeRetro;')
s=replace(s,'created.addJavascriptInterface(new ArcadeBridge(boundGeneration, boundOffline), "ArcadeNative");','created.addJavascriptInterface(new ArcadeBridge(boundGeneration, boundOffline), "ArcadeNative");\n            if(nativeRetro!=null)nativeRetro.close();\n            nativeRetro=new app.familyarcade.bridge.NativeRomBridge(this);nativeRetro.bind(created);')
s=replace(s,'public void onPageFinished(WebView view, String url) {','public void onPageFinished(WebView view, String url) {\n            if(nativeRetro!=null)nativeRetro.pageFinished(view,url);')
s=replace(s,'super.onActivityResult(requestCode, resultCode, data);','super.onActivityResult(requestCode, resultCode, data);\n        if(nativeRetro!=null&&nativeRetro.activityResult(requestCode,resultCode))return;')
s=replace(s,'protected void onDestroy() {','protected void onDestroy() {\n        if(nativeRetro!=null)nativeRetro.close();')
f.write_text(s)
f=java/'com/familyarcade/platform/ApkUpdateProvider.java';f.write_text(replace(f.read_text(),'content://com.familyarcade.platform.apkupdate/','content://com.familyarcade.platform.nativepreview.apkupdate/'))
# Preview deliberately cannot install normal Arcade releases over itself.
f=java/'com/familyarcade/platform/ApkUpdater.java';f.write_text(replace(f.read_text(),'void check() { check(false); }','void check() { /* Separate preview: keep production updater disabled. */ }'))
common(phone,java,manifest,'com.familyarcade.platform.nativepreview')
# The disposable-signed TV v1.0.0 cannot update in place. New package preserves its data.
manifest=tv/'AndroidManifest.xml'
s=manifest.read_text()
s=replace(s,'package="app.familyarcade.tv"','package="app.familyarcade.tv.nativepreview"')
s=replace(s,'android:versionCode="1" android:versionName="1.0.0"','android:versionCode="2" android:versionName="1.1.0-native-preview"')
s=replace(s,'android:name=".MainActivity"','android:name="app.familyarcade.tv.MainActivity"')
s=replace(s,'android:label="Arcade TV"','android:label="Arcade TV Native Preview"')
manifest.write_text(s)
java=tv/'src'
f=java/'app/familyarcade/tv/MainActivity.java';s=f.read_text()
s=replace(s,'WebView web; Cursor cursor;','app.familyarcade.bridge.NativeRomBridge nativeRetro; WebView web; Cursor cursor;')
s=replace(s,'web.addJavascriptInterface(new PadBridge(),"ArcadeTvPads");','web.addJavascriptInterface(new PadBridge(),"ArcadeTvPads");\n  nativeRetro=new app.familyarcade.bridge.NativeRomBridge(this);nativeRetro.bind(web);')
s=replace(s,'public void onPageFinished(WebView v,String url){probe();}','public void onPageFinished(WebView v,String url){nativeRetro.pageFinished(v,url);probe();}')
s=replace(s,'super.onActivityResult(request,result,data);','super.onActivityResult(request,result,data);if(nativeRetro.activityResult(request,result))return;')
s=replace(s,'public void onDestroy(){','public void onDestroy(){nativeRetro.close();')
f.write_text(s)
common(tv,java,manifest,'app.familyarcade.tv.nativepreview')
