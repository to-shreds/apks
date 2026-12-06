#!/usr/bin/env python3
"""Patch generated TV module only; keep 1.2.1 navigation and controls."""
from pathlib import Path
import sys
root=Path(sys.argv[1]);main=root/'tv/src/main'
p=main/'java/app/familyarcade/nativeengine/NativeActivity.kt'
s=p.read_text()
def rep(a,b):
 global s
 assert s.count(a)==1,(a[:100],s.count(a))
 s=s.replace(a,b,1)
rep('import java.util.concurrent.TimeUnit','import java.util.concurrent.TimeUnit\nimport java.util.concurrent.Executors\nimport java.util.concurrent.atomic.AtomicBoolean')
rep(' private var ready=false',' private var ready=false\n private val saveWriter=Executors.newSingleThreadExecutor()\n private val autoSavePending=AtomicBoolean(false)\n private var lastWrittenRam:ByteArray?=null')
# Snapshot SRAM on GL thread; compare and persist on one background writer.
# Explicit exit/pause waits only bounded time for already queued snapshot+write.
a=s.index(' private fun saveRam(wait:Boolean){')
b=s.index(' private fun saveState(load:Boolean){',a)
s=s[:a]+''' private fun saveRam(wait:Boolean){
  val view=retro?:return;val dir=gameDir?:return;if(!ready)return
  if(!wait&&!autoSavePending.compareAndSet(false,true))return
  val done=CountDownLatch(1)
  fun complete(){if(!wait)autoSavePending.set(false);done.countDown()}
  try{view.queueEvent{
   try{
    val bytes=view.serializeSRAM(false)
    // GL thread only takes the emulator snapshot. File I/O, comparison,
    // AtomicFile's fsync and disk writes run on the dedicated worker.
    saveWriter.execute{
     try{if(bytes.isNotEmpty()&&lastWrittenRam?.contentEquals(bytes)!=true){
      writeAtomic(File(dir,"native.srm"),bytes)
      lastWrittenRam=bytes
     }}catch(e:Throwable){android.util.Log.w("ArcadeNative","SRAM save failed",e)}finally{complete()}
    }
   }catch(e:Throwable){android.util.Log.w("ArcadeNative","SRAM snapshot failed",e);complete()}
  }}catch(e:Throwable){complete()}
  if(wait)try{done.await(1200,TimeUnit.MILLISECONDS)}catch(_:InterruptedException){}
 }
'''+s[b:]
rep('super.onDestroy();romFile?.delete()','super.onDestroy();saveWriter.shutdown();romFile?.delete()')
# Low render resolution on TV; preserve native aspect and game-specific upstream INI.
# Do not disable framebuffer emulation or force costly synchronous copies.
rep('variables=arrayOf(Variable("mupen64plus-43screensize","640x480"),Variable("mupen64plus-aspect","4:3"))','''variables=arrayOf(
      Variable("mupen64plus-43screensize","320x240"),
      Variable("mupen64plus-aspect","4:3"),
      Variable("mupen64plus-EnableFBEmulation","True"),
      Variable("mupen64plus-GLideN64IniBehaviour","late"),
      Variable("mupen64plus-HybridFilter","False"))''')
p.write_text(s)
gradle=root/'tv/build.gradle'
s=gradle.read_text()
assert "applicationId 'app.familyarcade.tv.hybridnav'" in s and "versionCode 4; versionName '1.2.1-native-preview'" in s
s=s.replace("applicationId 'app.familyarcade.tv.hybridnav'","applicationId 'app.familyarcade.tv.hybridfix'").replace("versionCode 4; versionName '1.2.1-native-preview'","versionCode 5; versionName '1.2.2-native-preview'")
gradle.write_text(s)
p=main/'AndroidManifest.xml';s=p.read_text()
assert 'app.familyarcade.tv.hybridnav.native-rom' in s
p.write_text(s.replace('app.familyarcade.tv.hybridnav.native-rom','app.familyarcade.tv.hybridfix.native-rom'))
notice=main/'assets/licenses/LICENSE-NOTICE.md'
with notice.open('a') as f:f.write('\nMario Kart 64 GLideN64 upstream microcode backport: https://github.com/gonetz/GLideN64/commit/525625907e9c11ef1326d9775276d0bfed7beba3\nBuild-specific source: https://github.com/to-shreds/apks/tree/main/.build/arcade-native/tv-performance\n')
print('PASS patched native save worker and lower TV rendering resolution')
