package app.familyarcade.bridge;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;

public final class NativeRomBridge {
 public static final int REQUEST=9734;
 public static final String ENGINE="app.familyarcade.nativeengine";
 static final long MAX=80L*1024*1024;
 final Activity owner;
 final String token=UUID.randomUUID().toString();
 String id="",title="",hash="",state="idle";
 long expected,received;
 File temp,complete;
 OutputStream out;
 MessageDigest digest;
 WebView bound;
 public NativeRomBridge(Activity activity){owner=activity;}
 public void bind(WebView view){bound=view;view.addJavascriptInterface(this,"ArcadeNativeRetro");}
 public void pageFinished(WebView view,String url){
  if(bound!=view)return;
  try{Uri u=Uri.parse(url);if(!"https".equals(u.getScheme())||!"to-shreds.github.io".equals(u.getHost())||u.getPort()!=-1&&u.getPort()!=443||u.getPath()==null||!u.getPath().startsWith("/arcade/"))return;
   view.evaluateJavascript("Object.defineProperty(window,'__arcadeNativeRetroToken',{value:'"+token+"',configurable:true});window.dispatchEvent(new Event('arcadenativeretroready'));",null);
  }catch(Exception ignored){}
 }
 private boolean authorized(String value){return token.equals(value);}
 private Intent intent(){return new Intent("app.familyarcade.nativeengine.PLAY").setClassName(ENGINE,ENGINE+".NativeActivity");}
 @JavascriptInterface public boolean available(String key){
  if(!authorized(key))return false;
  try{ActivityManager am=(ActivityManager)owner.getSystemService(Activity.ACTIVITY_SERVICE);
   if(am==null||am.getDeviceConfigurationInfo().reqGlEsVersion<0x30000)return false;
   boolean abi=false;for(String a:Build.SUPPORTED_ABIS)if(a.equals("arm64-v8a")||a.equals("armeabi-v7a"))abi=true;
   return abi&&owner.getPackageManager().resolveActivity(intent(),0)!=null;
  }catch(Exception e){return false;}
 }
 static File directory(Activity activity){return new File(activity.getCacheDir(),"native-rom-bridge");}
 @JavascriptInterface public synchronized String begin(String key,String label,String sha,long size){
  if(!available(key)||size<4||size>MAX||sha==null||!sha.matches("[a-f0-9]{64}")||"starting".equals(state)||"playing".equals(state))return "";
  clear();id=UUID.randomUUID().toString();title=label==null?"Nintendo 64":label.substring(0,Math.min(100,label.length()));hash=sha;expected=size;received=0;state="staging";
  try{File dir=directory(owner);if(!dir.exists()&&!dir.mkdirs())throw new IOException();temp=new File(dir,id+".part");complete=new File(dir,id+".rom");out=new BufferedOutputStream(new FileOutputStream(temp));digest=MessageDigest.getInstance("SHA-256");return id;}
  catch(Exception e){clear();return "";}
 }
 @JavascriptInterface public synchronized boolean append(String key,String session,String encoded){
  if(!authorized(key)||!id.equals(session)||!"staging".equals(state)||encoded==null||encoded.length()>180000)return false;
  try{byte[] bytes=Base64.decode(encoded,Base64.NO_WRAP);if(bytes.length==0||received+bytes.length>expected)throw new IOException();out.write(bytes);digest.update(bytes);received+=bytes.length;return true;}catch(Exception e){clear();return false;}
 }
 @JavascriptInterface public synchronized void cancel(String key,String session){if(authorized(key)&&id.equals(session)&&"staging".equals(state))clear();}
 @JavascriptInterface public synchronized boolean launch(String key,String session){
  if(!authorized(key)||!id.equals(session)||!"staging".equals(state))return false;
  try{out.close();out=null;if(received!=expected||!hex(digest.digest()).equals(hash)||!temp.renameTo(complete))throw new IOException();
   state="starting";final String launchId=id;final String launchTitle=title;
   final Uri uri=Uri.parse("content://"+owner.getPackageName()+".native-rom/"+id+".rom");
   owner.runOnUiThread(()->{
    synchronized(NativeRomBridge.this){
     if(!id.equals(launchId)||!"starting".equals(state))return;
     try{Intent i=intent().setDataAndType(uri,"application/octet-stream").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("ROM",uri));i.putExtra("title",launchTitle);owner.startActivityForResult(i,REQUEST);state="playing";}
     catch(Exception error){state="failed";removeFiles();}
    }
   });return true;
  }catch(Exception e){clear();return false;}
 }
 @JavascriptInterface public synchronized String result(String key,String session){return authorized(key)&&id.equals(session)?state:"unknown";}
 public synchronized boolean activityResult(int request,int result){
  if(request!=REQUEST)return false;
  state=result==Activity.RESULT_OK?"returned":result==Activity.RESULT_CANCELED?"cancelled":"failed";
  try{owner.revokeUriPermission(Uri.parse("content://"+owner.getPackageName()+".native-rom/"+id+".rom"),Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
  removeFiles();return true;
 }
 public synchronized void close(){if("staging".equals(state))clear();}
 private void clear(){removeFiles();state="idle";id="";}
 private void removeFiles(){try{if(out!=null)out.close();}catch(IOException ignored){}out=null;if(temp!=null)temp.delete();if(complete!=null)complete.delete();temp=null;complete=null;}
 static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.US,"%02x",v&255));return s.toString();}
}
