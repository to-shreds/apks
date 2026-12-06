// SPDX-License-Identifier: GPL-3.0-or-later
package app.familyarcade.nativeengine

import android.app.AlertDialog
import android.app.Activity
import android.content.Intent
import android.content.Context
import android.hardware.input.InputManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.AtomicFile
import android.view.*
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.Variable
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class NativeActivity : ComponentActivity(), InputManager.InputDeviceListener {
 private val handler=Handler(Looper.getMainLooper())
 private lateinit var root:FrameLayout
 private var retro:GLRetroView?=null
 private var gameDir:File?=null
 private var romFile:File?=null
 private var ready=false
 private var failed=false
 private var menu:AlertDialog?=null
 private val ports=linkedMapOf<Int,Int>()
 private val held=mutableMapOf<Int,MutableSet<Int>>()
 private val triggers=mutableMapOf<Int,BooleanArray>()
 private lateinit var input:InputManager
 private var controls:LinearLayout?=null
 private var touchEnabled=false
 private val keys=setOf(KeyEvent.KEYCODE_BUTTON_A,KeyEvent.KEYCODE_BUTTON_B,KeyEvent.KEYCODE_BUTTON_X,KeyEvent.KEYCODE_BUTTON_Y,KeyEvent.KEYCODE_BUTTON_L1,KeyEvent.KEYCODE_BUTTON_L2,KeyEvent.KEYCODE_BUTTON_R1,KeyEvent.KEYCODE_BUTTON_R2,KeyEvent.KEYCODE_BUTTON_START,KeyEvent.KEYCODE_BUTTON_SELECT,KeyEvent.KEYCODE_BUTTON_THUMBL,KeyEvent.KEYCODE_BUTTON_THUMBR,KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_DPAD_DOWN,KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_RIGHT)
 private val autosave=object:Runnable{override fun run(){if(ready&&hasWindowFocus())saveRam(false);handler.postDelayed(this,20000)}}
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
  immersive();root=FrameLayout(this);setContentView(root);input=getSystemService(Context.INPUT_SERVICE) as InputManager;input.registerInputDeviceListener(this,handler)
  val fromArcade=intent.action=="app.familyarcade.nativeengine.PLAY"
  if(fromArcade){
   if(callingPackage !in setOf("com.familyarcade.platform","com.familyarcade.platform.nativepreview","app.familyarcade.tv","app.familyarcade.tv.nativepreview")||intent.data?.scheme!="content"){finish();return}
   open(intent.data!!)
  }else welcome()
 }
 private fun welcome(){
  val layout=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(28,28,28,28)}
  layout.addView(TextView(this).apply{text="Arcade Native Engine\nNintendo 64 • Local play\nOpen a game from Arcade or choose your own ROM.";textSize=22f;gravity=Gravity.CENTER})
  layout.addView(Button(this).apply{text="Open N64 ROM";setOnClickListener{
   try{startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),41)}catch(e:Exception){fail("No file picker available. Open a game from Arcade.")}
  }})
  root.removeAllViews();root.addView(layout,FrameLayout.LayoutParams(-1,-1))
 }
 @Deprecated("Legacy document picker supports Fire OS")
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode==41&&resultCode==Activity.RESULT_OK)data?.data?.let{open(it)}
 }
 private fun open(uri:Uri){
  root.removeAllViews()
  root.addView(TextView(this).apply{text="Preparing native Nintendo 64…";textSize=24f;gravity=Gravity.CENTER},FrameLayout.LayoutParams(-1,-1))
  lifecycleScope.launch {
   try{
    val prepared=withContext(Dispatchers.IO){
     val core=File(applicationInfo.nativeLibraryDir,"libmupen64plus_next_libretro_android.so");require(core.isFile){"Native core missing for this device"}
     val temp=File.createTempFile("arcade-n64-", ".z64",cacheDir)
     try{
      val hash=RomFiles.extract(contentResolver.openInputStream(uri)?:error("ROM unavailable"),temp)
      val dir=File(filesDir,"n64-saves/$hash").apply{mkdirs()}
      Triple(core,temp,dir)
     }catch(e:Exception){temp.delete();throw e}
    }
    romFile=prepared.second;gameDir=prepared.third
    val data=GLRetroViewData(this@NativeActivity).apply{
     coreFilePath=prepared.first.absolutePath;gameFilePath=prepared.second.absolutePath
     systemDirectory=File(filesDir,"system").apply{mkdirs()}.absolutePath
     savesDirectory=prepared.third.absolutePath
     saveRAMState=File(prepared.third,"native.srm").takeIf{it.isFile&&it.length() in 1..(16L*1024*1024)}?.readBytes()
     variables=arrayOf(Variable("mupen64plus-43screensize","640x480"),Variable("mupen64plus-aspect","4:3"))
     rumbleEventsEnabled=false
    }
    val view=GLRetroView(this@NativeActivity,data)
    retro=view
    lifecycle.addObserver(view)
    root.removeAllViews();root.addView(view,FrameLayout.LayoutParams(-1,-1))
    view.isFocusableInTouchMode=true;view.requestFocus()
    installOverlay()
    launch { view.getGLRetroErrors().first(); fail("The native core reported an error. Return to Arcade and choose Browser.") }
    val first=withTimeoutOrNull(25000){view.getGLRetroEvents().first{it is GLRetroView.GLRetroEvents.FrameRendered}}
    if(first==null){fail("The native core did not render a frame. Try Browser mode.");return@launch}
    ready=true;setResult(Activity.RESULT_OK);handler.postDelayed(autosave,20000)
   }catch(e:CancellationException){throw e}catch(e:Throwable){fail(e.message?.take(150)?:"Native engine could not start")}
  }
 }
 private fun immersive(){window.decorView.systemUiVisibility=5894}
 override fun onWindowFocusChanged(focus:Boolean){super.onWindowFocusChanged(focus);if(focus)immersive()else releaseAll()}
 private fun fail(message:String){
  if(failed||isFinishing||isDestroyed)return
  failed=true;ready=false;setResult(Activity.RESULT_FIRST_USER)
  AlertDialog.Builder(this).setTitle("Native emulator unavailable").setMessage(message).setCancelable(false).setPositiveButton("Return to Arcade"){_,_->finish()}.show()
 }
 private fun gamepad(device:InputDevice?):Boolean=device!=null&&!device.isVirtual&&((device.sources and InputDevice.SOURCE_GAMEPAD)==InputDevice.SOURCE_GAMEPAD||(device.sources and InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK)
 private fun port(device:InputDevice?):Int? {
  if(!gamepad(device))return null
  val id=device!!.id
  return ports[id]?:((0..3).firstOrNull{it !in ports.values}?.also{ports[id]=it;Toast.makeText(this,"Player ${it+1}: ${device.name}",Toast.LENGTH_SHORT).show();controls?.visibility=View.GONE})
 }
 private fun map(k:Int)=when(k){KeyEvent.KEYCODE_BUTTON_A->KeyEvent.KEYCODE_BUTTON_B;KeyEvent.KEYCODE_BUTTON_B->KeyEvent.KEYCODE_BUTTON_A;KeyEvent.KEYCODE_BUTTON_X->KeyEvent.KEYCODE_BUTTON_Y;KeyEvent.KEYCODE_BUTTON_Y->KeyEvent.KEYCODE_BUTTON_X;else->k}
 private fun send(port:Int,key:Int,down:Boolean){
  val set=held.getOrPut(port){mutableSetOf()}
  if(if(down)set.add(key) else set.remove(key))retro?.sendKeyEvent(if(down)KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP,key,port)
 }
 override fun dispatchKeyEvent(e:KeyEvent):Boolean{
  if(e.keyCode==KeyEvent.KEYCODE_MENU||e.keyCode==KeyEvent.KEYCODE_BUTTON_MODE){if(e.action==KeyEvent.ACTION_DOWN&&e.repeatCount==0&&ready)openMenu();return true}
  if(menu?.isShowing==true)return super.dispatchKeyEvent(e)
  if(!ready)return super.dispatchKeyEvent(e)
  if(e.keyCode in keys&&gamepad(e.device)){val p=port(e.device)?:return true;send(p,map(e.keyCode),e.action==KeyEvent.ACTION_DOWN)
   if(e.action==KeyEvent.ACTION_DOWN&&held[p]?.containsAll(listOf(KeyEvent.KEYCODE_BUTTON_START,KeyEvent.KEYCODE_BUTTON_SELECT))==true)openMenu()
   return true}
  return super.dispatchKeyEvent(e)
 }
 private fun axis(e:MotionEvent,id:Int):Float{
  val r=e.device?.getMotionRange(id,e.source)?:return 0f
  val v=e.getAxisValue(id)
  return if(kotlin.math.abs(v)<maxOf(.13f,r.flat))0f else v.coerceIn(-1f,1f)
 }
 override fun dispatchGenericMotionEvent(e:MotionEvent):Boolean{
  if(!ready||menu?.isShowing==true||e.actionMasked!=MotionEvent.ACTION_MOVE||e.source and InputDevice.SOURCE_JOYSTICK!=InputDevice.SOURCE_JOYSTICK||!gamepad(e.device))return super.dispatchGenericMotionEvent(e)
  val p=port(e.device)?:return true
  val v=retro?:return true
  v.sendMotionEvent(GLRetroView.MOTION_SOURCE_DPAD,axis(e,MotionEvent.AXIS_HAT_X),axis(e,MotionEvent.AXIS_HAT_Y),p)
  v.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT,axis(e,MotionEvent.AXIS_X),axis(e,MotionEvent.AXIS_Y),p)
  val z=e.device?.getMotionRange(MotionEvent.AXIS_Z,e.source)!=null&&e.device?.getMotionRange(MotionEvent.AXIS_RZ,e.source)!=null
  v.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_RIGHT,axis(e,if(z)MotionEvent.AXIS_Z else MotionEvent.AXIS_RX),axis(e,if(z)MotionEvent.AXIS_RZ else MotionEvent.AXIS_RY),p)
  val l=maxOf(axis(e,MotionEvent.AXIS_LTRIGGER),axis(e,MotionEvent.AXIS_BRAKE))>.5f
  val r=maxOf(axis(e,MotionEvent.AXIS_RTRIGGER),axis(e,MotionEvent.AXIS_GAS))>.5f
  val previous=triggers.getOrPut(p){BooleanArray(2)}
  if(previous[0]!=l){previous[0]=l;send(p,KeyEvent.KEYCODE_BUTTON_L2,l)}
  if(previous[1]!=r){previous[1]=r;send(p,KeyEvent.KEYCODE_BUTTON_R2,r)}
  return true
 }
 private fun release(p:Int){
  held[p]?.toList()?.forEach{send(p,it,false)};triggers.remove(p)
  for(source in listOf(GLRetroView.MOTION_SOURCE_DPAD,GLRetroView.MOTION_SOURCE_ANALOG_LEFT,GLRetroView.MOTION_SOURCE_ANALOG_RIGHT))retro?.sendMotionEvent(source,0f,0f,p)
 }
 private fun releaseAll(){if(retro!=null)for(p in 0..3)release(p)}
 override fun onInputDeviceAdded(id:Int){}
 override fun onInputDeviceChanged(id:Int){}
 override fun onInputDeviceRemoved(id:Int){ports.remove(id)?.let{release(it)}}
 private fun installOverlay(){
  val menuButton=Button(this).apply{text="Menu";alpha=.7f;setOnClickListener{if(ready)openMenu()};isFocusable=false}
  root.addView(menuButton,FrameLayout.LayoutParams(-2,-2,Gravity.TOP or Gravity.END))
  val bar=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL;alpha=.73f}
  fun button(text:String,key:Int):Button=Button(this).apply{
   this.text=text;minWidth=0;isFocusable=false
   setOnTouchListener{_,event->if(ready){when(event.actionMasked){MotionEvent.ACTION_DOWN->send(0,key,true);MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->send(0,key,false)}};true}
  }
  val stick=object:View(this){
   val paint=android.graphics.Paint(3)
   override fun onDraw(c:android.graphics.Canvas){paint.color=0xAA606060.toInt();c.drawCircle(width/2f,height/2f,minOf(width,height)/2f-3,paint);paint.color=0xFFEEEEEE.toInt();c.drawCircle(width/2f,height/2f,minOf(width,height)/6f,paint)}
   override fun onTouchEvent(e:MotionEvent):Boolean{
    if(ready){val down=e.actionMasked!=MotionEvent.ACTION_UP&&e.actionMasked!=MotionEvent.ACTION_CANCEL
     retro?.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT,if(down)(2*e.x/width-1).coerceIn(-1f,1f)else 0f,if(down)(2*e.y/height-1).coerceIn(-1f,1f)else 0f,0)
    };return true
   }
  }
  val dp=resources.displayMetrics.density
  bar.addView(stick,LinearLayout.LayoutParams((112*dp).toInt(),(112*dp).toInt()))
  for((label,key)in listOf("Z" to KeyEvent.KEYCODE_BUTTON_L2,"L" to KeyEvent.KEYCODE_BUTTON_L1,"R" to KeyEvent.KEYCODE_BUTTON_R1,"Start" to KeyEvent.KEYCODE_BUTTON_START,"B" to KeyEvent.KEYCODE_BUTTON_A,"A" to KeyEvent.KEYCODE_BUTTON_B))bar.addView(button(label,key))
  controls=bar
  touchEnabled=!packageManager.hasSystemFeature("android.software.leanback")
  bar.visibility=if(touchEnabled)View.VISIBLE else View.GONE
  root.addView(bar,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM))
 }
 private fun writeAtomic(file:File,bytes:ByteArray){if(bytes.isEmpty()||bytes.size>64*1024*1024)return;val atomic=AtomicFile(file);val out=atomic.startWrite();try{out.write(bytes);atomic.finishWrite(out)}catch(e:Exception){atomic.failWrite(out);throw e}}
 private fun saveRam(wait:Boolean){
  val view=retro?:return;val dir=gameDir?:return;if(!ready)return
  val done=CountDownLatch(1)
  view.queueEvent{try{writeAtomic(File(dir,"native.srm"),view.serializeSRAM(false))}catch(_:Throwable){}finally{done.countDown()}}
  if(wait)try{done.await(450,TimeUnit.MILLISECONDS)}catch(_:InterruptedException){}
 }
 private fun saveState(load:Boolean){
  val view=retro?:return;val dir=gameDir?:return;if(!ready)return
  view.queueEvent{val ok=runCatching{
   val file=File(dir,"quick.state")
   if(load){require(file.isFile&&file.length() in 1..(64L*1024*1024));require(view.unserializeState(file.readBytes(),false))}else writeAtomic(file,view.serializeState(false))
  }.isSuccess;runOnUiThread{Toast.makeText(this,if(ok)if(load)"Native state loaded" else "Native state saved" else "State operation failed",Toast.LENGTH_SHORT).show()}}
 }
 private fun openMenu(){
  if(menu?.isShowing==true)return
  releaseAll()
  val labels=arrayOf("Resume","Save quick state","Load quick state","Toggle touch controls","Return to Arcade")
  menu=AlertDialog.Builder(this).setTitle("Native N64 • ${ports.size} controller(s)").setItems(labels){_,i->when(i){1->saveState(false);2->saveState(true);3->{touchEnabled=!touchEnabled;controls?.visibility=if(touchEnabled)View.VISIBLE else View.GONE};4->{saveRam(true);finish()}}}.create()
  menu!!.show()
 }
 @Deprecated("Fire TV back key")
 override fun onBackPressed(){if(ready)openMenu()else finish()}
 override fun onPause(){releaseAll();saveRam(true);super.onPause()}
 override fun onDestroy(){handler.removeCallbacksAndMessages(null);input.unregisterInputDeviceListener(this);super.onDestroy();romFile?.delete()}
}
