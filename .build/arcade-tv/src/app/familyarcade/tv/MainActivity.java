package app.familyarcade.tv;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.hardware.input.InputManager;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.util.*;
import org.json.*;

public class MainActivity extends Activity implements InputManager.InputDeviceListener {
 static final String HOME="https://to-shreds.github.io/arcade/";
 static final int AUTO=0,POINTER=1,KEYBOARD=2;
 static final int[] WEB_KEYS={KeyEvent.KEYCODE_Z,KeyEvent.KEYCODE_X,KeyEvent.KEYCODE_A,KeyEvent.KEYCODE_S,KeyEvent.KEYCODE_Q,KeyEvent.KEYCODE_W,KeyEvent.KEYCODE_SPACE,KeyEvent.KEYCODE_E,KeyEvent.KEYCODE_SHIFT_RIGHT,KeyEvent.KEYCODE_ENTER,0,0,KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_DPAD_DOWN,KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_RIGHT};
 final Handler handler=new Handler(Looper.getMainLooper());
 final Map<Integer,PadState> pads=new LinkedHashMap<>();
 final boolean[] remote=new boolean[4], delivered=new boolean[16];
 WebView web; Cursor cursor; InputManager input; boolean active,probeBusy,touchDown,remoteClick,forceCursor; volatile int mode=AUTO; volatile boolean retro;
 float x=-1,y=-1; long downTime, lastProbe; int clickOwner=-1; volatile String snapshot="[]";
 ValueCallback<Uri[]> chooser; AlertDialog menu,diagnostics; TextView diagnosticText;
 final Runnable tick=new Runnable(){public void run(){if(!active)return;step();handler.postDelayed(this,16);}};
 @Override public void onCreate(Bundle state){
  super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);immersive();
  mode=getPreferences(0).getInt("mode",AUTO);
  FrameLayout root=new FrameLayout(this);web=new WebView(this);cursor=new Cursor();root.addView(web,new FrameLayout.LayoutParams(-1,-1));root.addView(cursor,new FrameLayout.LayoutParams(-1,-1));setContentView(root);
  web.setFocusable(true);web.setFocusableInTouchMode(true);web.requestFocus();
  WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setDatabaseEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMediaPlaybackRequiresUserGesture(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);
  web.addJavascriptInterface(new PadBridge(),"ArcadeTvPads");
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,String url){return !trusted(url);}
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return r.isForMainFrame()&&!trusted(r.getUrl().toString());}
   @Override public void onPageStarted(WebView v,String url,Bitmap icon){retro=false;releaseOutputs();lastProbe=0;}
   @Override public void onPageFinished(WebView v,String url){probe();}
   @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame())Toast.makeText(MainActivity.this,"Arcade could not load. Menu → Refresh online.",Toast.LENGTH_LONG).show();}
  });
  web.setWebChromeClient(new WebChromeClient(){
   @Override public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams params){
    if(chooser!=null)chooser.onReceiveValue(null);chooser=cb;
    try{startActivityForResult(params.createIntent(),21);return true;}catch(Exception e){chooser=null;cb.onReceiveValue(null);return true;}
   }
  });
  input=(InputManager)getSystemService(INPUT_SERVICE);input.registerInputDeviceListener(this,handler);scan();
  web.loadUrl(HOME);Toast.makeText(this,"D-pad / stick moves pointer. A selects. Fire remote Menu opens controls.",Toast.LENGTH_LONG).show();
 }
 static boolean trusted(String url){try{Uri u=Uri.parse(url);return "https".equals(u.getScheme())&&"to-shreds.github.io".equals(u.getHost())&&(u.getPort()==-1||u.getPort()==443)&&u.getPath()!=null&&u.getPath().startsWith("/arcade/");}catch(Exception e){return false;}}
 private final class PadBridge { @JavascriptInterface public String getPads(){return mode==AUTO&&retro?snapshot:"[]";} }
 // Install only in the Arcade's same-origin documents. No privileged actions are exposed.
 static final String SCRIPT="(function(){if(location.origin!=='https://to-shreds.github.io'||location.pathname.indexOf('/arcade/')!==0)return false;var retro=false;function walk(w,d){if(d>4)return;try{if(w.location.origin!==location.origin||w.location.pathname.indexOf('/arcade/')!==0)return;var r=w.location.pathname.indexOf('/arcade/retro/')===0||w.location.pathname==='/arcade/retro';if(r){retro=true;if(!w.__arcadeTvPadInstalled){var bridge=window.ArcadeTvPads;Object.defineProperty(w.navigator,'getGamepads',{configurable:true,value:function(){try{var src=JSON.parse(bridge.getPads()),out=[null,null,null,null];src.forEach(function(p){p.buttons=p.buttons.map(function(v){return {value:v,pressed:v>.5,touched:v>0};});p.timestamp=w.performance.now();out[p.index]=p;});return out;}catch(e){return [null,null,null,null];}}});w.__arcadeTvPadInstalled=true;}}for(var i=0;i<w.frames.length;i++)walk(w.frames[i],d+1);}catch(e){}}walk(window,0);return retro;})()";
 void probe(){if(probeBusy||web==null||!trusted(web.getUrl()))return;probeBusy=true;web.evaluateJavascript(SCRIPT,result->{probeBusy=false;boolean next="true".equals(result);if(next!=retro){reset();retro=next;forceCursor=false;}});}
 boolean gamepad(InputDevice d){return d!=null&&!d.isVirtual()&&((d.getSources()&InputDevice.SOURCE_GAMEPAD)==InputDevice.SOURCE_GAMEPAD||(d.getSources()&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK);}
 void scan(){
  Set<Integer> now=new HashSet<>();int[] ids=InputDevice.getDeviceIds();Arrays.sort(ids);
  for(int id:ids){InputDevice d=InputDevice.getDevice(id);if(gamepad(d)){now.add(id);if(!pads.containsKey(id)){int i=0;while(i<4&&used(i))i++;if(i<4)pads.put(id,new PadState(i,d.getName()));}}}
  boolean removed=false;for(Iterator<Integer> it=pads.keySet().iterator();it.hasNext();){if(!now.contains(it.next())){it.remove();removed=true;}}if(removed)releaseOutputs();publish();
 }
 boolean used(int i){for(PadState p:pads.values())if(p.index==i)return true;return false;}
 PadState primary(){PadState p=null;for(PadState v:pads.values())if(p==null||v.index<p.index)p=v;return p;}
 void publish(){try{JSONArray arr=new JSONArray();for(PadState p:pads.values()){JSONObject o=new JSONObject();o.put("index",p.index);o.put("id",p.name);o.put("connected",true);o.put("mapping","standard");JSONArray b=new JSONArray(),a=new JSONArray();for(int i=0;i<17;i++)b.put(p.button(i));for(float v:p.axes)a.put(v);o.put("buttons",b);o.put("axes",a);arr.put(o);}snapshot=arr.toString();}catch(JSONException ignored){snapshot="[]";}}
 @Override public void onInputDeviceAdded(int id){scan();}
 @Override public void onInputDeviceRemoved(int id){scan();}
 @Override public void onInputDeviceChanged(int id){scan();}
 static int button(int key){switch(key){
  case KeyEvent.KEYCODE_BUTTON_A:case KeyEvent.KEYCODE_DPAD_CENTER:return 0;
  case KeyEvent.KEYCODE_BUTTON_B:return 1;case KeyEvent.KEYCODE_BUTTON_X:return 2;case KeyEvent.KEYCODE_BUTTON_Y:return 3;
  case KeyEvent.KEYCODE_BUTTON_L1:return 4;case KeyEvent.KEYCODE_BUTTON_R1:return 5;
  case KeyEvent.KEYCODE_BUTTON_L2:return 6;case KeyEvent.KEYCODE_BUTTON_R2:return 7;
  case KeyEvent.KEYCODE_BUTTON_SELECT:return 8;case KeyEvent.KEYCODE_BUTTON_START:return 9;
  case KeyEvent.KEYCODE_BUTTON_THUMBL:return 10;case KeyEvent.KEYCODE_BUTTON_THUMBR:return 11;
  case KeyEvent.KEYCODE_DPAD_UP:return 12;case KeyEvent.KEYCODE_DPAD_DOWN:return 13;case KeyEvent.KEYCODE_DPAD_LEFT:return 14;case KeyEvent.KEYCODE_DPAD_RIGHT:return 15;
  case KeyEvent.KEYCODE_BUTTON_MODE:return 16;default:return -1;
 }}
 boolean direct(){return mode==AUTO&&retro;}
 boolean pointer(){return mode==POINTER||(mode==AUTO&&!retro);}
 boolean inDialog(){return (menu!=null&&menu.isShowing())||(diagnostics!=null&&diagnostics.isShowing());}
 @Override public boolean dispatchKeyEvent(KeyEvent e){
  int key=e.getKeyCode();boolean down=e.getAction()==KeyEvent.ACTION_DOWN;
  if(key==KeyEvent.KEYCODE_MENU){if(down&&e.getRepeatCount()==0&&!inDialog())showMenu();return true;}
  if(inDialog()){
   // Keep live diagnostics updated while allowing the Fire remote to dismiss dialogs.
   if(diagnostics!=null&&diagnostics.isShowing()&&gamepad(e.getDevice())&&button(key)>=0){updateKey(e);return true;}
   return super.dispatchKeyEvent(e);
  }
  if(gamepad(e.getDevice())){
   int b=button(key);if(b>=0){PadState p=updateKey(e);if(p==null)return true;
    if(!direct()&&p==primary()&&down&&e.getRepeatCount()==0){
     if(b==8||b==16){showMenu();return true;}
     if(pointer()&&b==1){goBack();return true;}
    }
    if(pointer()&&p==primary()&&b==0){forceCursor=true;click(down,1);}
    return true;
   }
  }
  int b=button(key);
  if(b>=12&&b<=15){remote[b-12]=down;forceCursor=true;return true;}
  if(key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER&&e.getDevice()!=null&&(e.getDevice().getSources()&InputDevice.SOURCE_DPAD)==InputDevice.SOURCE_DPAD){
   forceCursor=true;remoteClick=down;click(down,2);return true;
  }
  return super.dispatchKeyEvent(e);
 }
 PadState updateKey(KeyEvent e){int id=e.getDeviceId();PadState p=pads.get(id);if(p==null){scan();p=pads.get(id);}if(p!=null){int b=button(e.getKeyCode());if(b>=0)p.keys[b]=e.getAction()==KeyEvent.ACTION_DOWN?1:0;publish();}return p;}
 static InputDevice.MotionRange range(MotionEvent e,int axis){InputDevice d=e.getDevice();return d==null?null:d.getMotionRange(axis,e.getSource());}
 static float axis(MotionEvent e,int axis){InputDevice.MotionRange r=range(e,axis);if(r==null)return 0;float v=e.getAxisValue(axis);return Math.abs(v)<=r.getFlat()?0:PadState.clamp(v,-1,1);}
 static float trigger(MotionEvent e,int axis){InputDevice.MotionRange r=range(e,axis);return r==null?0:PadState.trigger(e.getAxisValue(axis),r.getMin());}
 @Override public boolean dispatchGenericMotionEvent(MotionEvent e){
  if(gamepad(e.getDevice())&&(e.getSource()&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK&&e.getActionMasked()==MotionEvent.ACTION_MOVE){
   PadState p=pads.get(e.getDeviceId());if(p==null){scan();p=pads.get(e.getDeviceId());}if(p!=null){
    p.axes[0]=axis(e,MotionEvent.AXIS_X);p.axes[1]=axis(e,MotionEvent.AXIS_Y);
    boolean zr=range(e,MotionEvent.AXIS_Z)!=null&&range(e,MotionEvent.AXIS_RZ)!=null;
    p.axes[2]=axis(e,zr?MotionEvent.AXIS_Z:MotionEvent.AXIS_RX);p.axes[3]=axis(e,zr?MotionEvent.AXIS_RZ:MotionEvent.AXIS_RY);
    p.hat(axis(e,MotionEvent.AXIS_HAT_X),axis(e,MotionEvent.AXIS_HAT_Y));
    p.analog[6]=Math.max(trigger(e,MotionEvent.AXIS_LTRIGGER),trigger(e,MotionEvent.AXIS_BRAKE));
    p.analog[7]=Math.max(trigger(e,MotionEvent.AXIS_RTRIGGER),trigger(e,MotionEvent.AXIS_GAS));publish();
   }return true;
  }return super.dispatchGenericMotionEvent(e);
 }
 void step(){
  long now=SystemClock.uptimeMillis();if(now-lastProbe>350){lastProbe=now;probe();if(diagnosticText!=null&&diagnostics!=null&&diagnostics.isShowing())renderDiagnostics();}
  if(inDialog()||!hasWindowFocus())return;
  int width=web.getWidth(),height=web.getHeight();if(width<2||height<2)return;if(x<0){x=width/2f;y=height/2f;}
  PadState p=primary();float dx=(remote[3]?1:0)-(remote[2]?1:0),dy=(remote[1]?1:0)-(remote[0]?1:0);
  if(pointer()&&p!=null){if(dx==0)dx=p.direction(15,14,0);if(dy==0)dy=p.direction(13,12,1);}
  if(dx!=0||dy!=0){forceCursor=true;float speed=Math.max(5,width/105f);x=PadState.clamp(x+dx*speed,1,width-2);y=PadState.clamp(y+dy*speed,1,height-2);if(touchDown)touch(MotionEvent.ACTION_MOVE);}
  if(mode==KEYBOARD&&p!=null){for(int i=0;i<16;i++){boolean pressed=p.button(i)>.5;if(i==12)pressed|=p.axes[1]<-.5;if(i==13)pressed|=p.axes[1]>.5;if(i==14)pressed|=p.axes[0]<-.5;if(i==15)pressed|=p.axes[0]>.5;sendKey(i,pressed);}}
  cursor.setVisibility(pointer()||forceCursor?View.VISIBLE:View.INVISIBLE);cursor.invalidate();
 }
 void sendKey(int i,boolean down){if(WEB_KEYS[i]==0||delivered[i]==down)return;delivered[i]=down;long t=SystemClock.uptimeMillis();web.dispatchKeyEvent(new KeyEvent(t,t,down?KeyEvent.ACTION_DOWN:KeyEvent.ACTION_UP,WEB_KEYS[i],0));}
 void click(boolean down,int owner){if(web.getWidth()<2)return;if(x<0){x=web.getWidth()/2f;y=web.getHeight()/2f;}if(down&&!touchDown){clickOwner=owner;downTime=SystemClock.uptimeMillis();touchDown=true;touch(MotionEvent.ACTION_DOWN);}else if(!down&&touchDown&&owner==clickOwner){touch(MotionEvent.ACTION_UP);touchDown=false;clickOwner=-1;}}
 void touch(int action){MotionEvent e=MotionEvent.obtain(downTime,SystemClock.uptimeMillis(),action,x,y,0);e.setSource(InputDevice.SOURCE_TOUCHSCREEN);web.dispatchTouchEvent(e);e.recycle();}
 void releaseOutputs(){if(web==null)return;if(touchDown){touch(MotionEvent.ACTION_CANCEL);touchDown=false;clickOwner=-1;}for(int i=0;i<16;i++)sendKey(i,false);Arrays.fill(remote,false);remoteClick=false;}
 void reset(){releaseOutputs();for(PadState p:pads.values())p.clear();publish();}
 void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894);}
 @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus){immersive();}else if(web!=null)reset();}
 @Override public void onResume(){super.onResume();active=true;scan();web.onResume();handler.removeCallbacks(tick);handler.post(tick);}
 @Override public void onPause(){active=false;handler.removeCallbacks(tick);reset();web.onPause();super.onPause();}
 @Override public void onDestroy(){input.unregisterInputDeviceListener(this);handler.removeCallbacksAndMessages(null);if(chooser!=null)chooser.onReceiveValue(null);web.removeJavascriptInterface("ArcadeTvPads");web.destroy();super.onDestroy();}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==21&&chooser!=null){ValueCallback<Uri[]> cb=chooser;chooser=null;cb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result,data));}}
 @Override public void onBackPressed(){goBack();}
 void goBack(){releaseOutputs();if(direct()){
  web.evaluateJavascript("(function(){try{var f=document.getElementById('shellGameFrame');var w=f?f.contentWindow:window;if(w.location.pathname.indexOf('/arcade/retro/')===0){w.dispatchEvent(new w.KeyboardEvent('keydown',{key:'Escape',code:'Escape',bubbles:true}));return true;}}catch(e){}return false;})()",r->{if(!"true".equals(r))backShell();});
 }else backShell();}
 void backShell(){web.evaluateJavascript("(function(){try{return !!(window.ArcadeShell&&window.ArcadeShell.handleNativeBack());}catch(e){return false;}})()",r->{if(!"true".equals(r))new AlertDialog.Builder(this).setMessage("Exit Arcade TV?").setNegativeButton("Stay",null).setPositiveButton("Exit",(d,w)->finish()).show();});}
 void showMenu(){reset();String[] options={"Auto controls (Emulator City / pointer)","Pointer controls (all games)","Keyboard controls (arrow keys, Z/X/A/S)","Controller test","Refresh online","Arcade Home","Exit"};
  menu=new AlertDialog.Builder(this).setTitle("Arcade TV controls").setItems(options,(d,i)->{
   if(i<=2){mode=i;getPreferences(0).edit().putInt("mode",mode).apply();forceCursor=false;reset();Toast.makeText(this,options[i],Toast.LENGTH_SHORT).show();}
   else if(i==3)showDiagnostics();else if(i==4){reset();web.reload();}else if(i==5){reset();web.loadUrl(HOME);}else finish();
  }).setNegativeButton("Close",null).create();menu.show();}
 void showDiagnostics(){reset();diagnosticText=new TextView(this);diagnosticText.setTextSize(18);diagnosticText.setPadding(30,20,30,20);
  diagnostics=new AlertDialog.Builder(this).setTitle("Controller test").setView(diagnosticText).setPositiveButton("Done",null).create();diagnostics.setOnDismissListener(d->{reset();diagnosticText=null;});diagnostics.setOnKeyListener((d,key,event)->{if(gamepad(event.getDevice())&&button(key)>=0){updateKey(event);return true;}return false;});diagnostics.show();diagnosticText.setFocusableInTouchMode(true);diagnosticText.requestFocus();diagnosticText.setOnGenericMotionListener((v,event)->dispatchGenericMotionEvent(event));renderDiagnostics();}
 void renderDiagnostics(){if(diagnosticText==null)return;StringBuilder b=new StringBuilder("Pair controllers in Fire TV Settings. Press buttons or move sticks.\n\n");if(pads.isEmpty())b.append("No game controllers detected.");
  for(PadState p:pads.values()){b.append("Controller ").append(p.index+1).append(": ").append(p.name).append("\nButtons: ");String[] names={"A","B","X","Y","L1","R1","L2","R2","Select","Start","L3","R3","Up","Down","Left","Right","Mode"};for(int i=0;i<17;i++)if(p.button(i)>.35)b.append(names[i]).append(' ');b.append("\nSticks: ");for(float v:p.axes)b.append(String.format(Locale.US,"%.2f  ",v));b.append("\n\n");}diagnosticText.setText(b.toString());}
 class Cursor extends View {Paint paint=new Paint(3);Cursor(){super(MainActivity.this);setFocusable(false);setClickable(false);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}protected void onDraw(Canvas c){if(x<0)return;paint.setStyle(Paint.Style.FILL);paint.setColor(0xAA17243A);c.drawCircle(x,y,13,paint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3);paint.setColor(0xFFFFFFFF);c.drawCircle(x,y,10,paint);paint.setColor(0xFF40D8BA);c.drawLine(x-16,y,x+16,y,paint);c.drawLine(x,y-16,x,y+16,paint);}}
}
