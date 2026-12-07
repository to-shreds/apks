package app.familytv.shell;
import android.app.Activity;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import android.graphics.Color;
import android.net.Uri;

public final class MainActivity extends Activity {
 private WebView web; private RoomServer server; private long lastStick; private boolean ready,party;
 @Override public void onCreate(Bundle state){
  super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  getWindow().getDecorView().setSystemUiVisibility(5894);
  party=getPackageName().contains(".party");
  try{
   server=new RoomServer(getAssets(),party);server.start();
   web=new WebView(this);web.setBackgroundColor(Color.rgb(13,21,36));web.setFocusable(true);web.setFocusableInTouchMode(true);
   WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setSupportMultipleWindows(false);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setMediaPlaybackRequiresUserGesture(true);
   web.setWebChromeClient(new WebChromeClient());
   web.setWebViewClient(new WebViewClient(){
    private boolean blocked(Uri u){return !"http".equals(u.getScheme())||!"127.0.0.1".equals(u.getHost())||u.getPort()!=server.port()||!("/"+(party?"party":"science")+".html").equals(u.getPath());}
    @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return blocked(r.getUrl());}
    @Override public boolean shouldOverrideUrlLoading(WebView v,String url){return blocked(Uri.parse(url));}
    @Override public void onPageFinished(WebView v,String url){ready=true;web.requestFocus();}
   });
   setContentView(web);web.loadUrl(server.hostUrl());
  }catch(Exception e){TextView error=new TextView(this);error.setText("Could not start the local app. Close it and try again.");error.setTextColor(Color.WHITE);error.setTextSize(22);error.setPadding(40,40,40,40);setContentView(error);}
 }
 private void send(String action){if(ready&&web!=null)web.evaluateJavascript("window.TV&&TV.input('"+action+"')","back".equals(action)?value->{if("false".equals(value))new android.app.AlertDialog.Builder(this).setTitle("Exit app?").setMessage("The current phone room will end if you exit.").setNegativeButton("Stay",null).setPositiveButton("Exit",(d,w)->finish()).show();}:null);}
 @Override public boolean dispatchKeyEvent(KeyEvent event){
  String a=null;switch(event.getKeyCode()){
   case KeyEvent.KEYCODE_DPAD_UP:a="up";break;case KeyEvent.KEYCODE_DPAD_DOWN:a="down";break;case KeyEvent.KEYCODE_DPAD_LEFT:a="left";break;case KeyEvent.KEYCODE_DPAD_RIGHT:a="right";break;case KeyEvent.KEYCODE_DPAD_CENTER:case KeyEvent.KEYCODE_BUTTON_A:a="ok";break;case KeyEvent.KEYCODE_BUTTON_B:case KeyEvent.KEYCODE_BACK:a="back";break;case KeyEvent.KEYCODE_BUTTON_SELECT:a="cursor";break;
  }
  if(a!=null&&ready){if(event.getAction()==KeyEvent.ACTION_DOWN&&(event.getRepeatCount()==0||("up down left right".contains(a))))send(a);return true;}return super.dispatchKeyEvent(event);
 }
 @Override public boolean dispatchGenericMotionEvent(MotionEvent e){
  if((e.getSource()&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK&&e.getAction()==MotionEvent.ACTION_MOVE&&ready){
   float x=e.getAxisValue(MotionEvent.AXIS_X),y=e.getAxisValue(MotionEvent.AXIS_Y);float hx=e.getAxisValue(MotionEvent.AXIS_HAT_X),hy=e.getAxisValue(MotionEvent.AXIS_HAT_Y);if(Math.abs(hx)>.5f)x=hx;if(Math.abs(hy)>.5f)y=hy;long now=android.os.SystemClock.uptimeMillis();if(Math.max(Math.abs(x),Math.abs(y))>.55f&&now-lastStick>150){send(Math.abs(x)>Math.abs(y)?(x<0?"left":"right"):(y<0?"up":"down"));lastStick=now;}return true;
  }return super.dispatchGenericMotionEvent(e);
 }
 @Override protected void onPause(){super.onPause();if(web!=null){web.onPause();web.evaluateJavascript("document.dispatchEvent(new Event('tvpause'))",null);}}
 @Override protected void onResume(){super.onResume();if(web!=null)web.onResume();}
 @Override protected void onDestroy(){ready=false;if(server!=null)server.close();if(web!=null){web.stopLoading();web.destroy();}super.onDestroy();}
}
