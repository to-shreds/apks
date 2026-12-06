#!/usr/bin/env python3
from pathlib import Path
import sys, shutil
root=Path(sys.argv[1]); here=Path(__file__).resolve().parent
main=root/'tv/src/main'; p=main/'java/app/familyarcade/tv/MainActivity.java'
s=p.read_text()
def rep(a,b):
 global s
 assert s.count(a)==1, (a[:120],s.count(a))
 s=s.replace(a,b,1)
rep('static final int AUTO=0,POINTER=1,KEYBOARD=2;', 'static final int AUTO=0,POINTER=1,KEYBOARD=2;')
rep('float x=-1,y=-1; long downTime, lastProbe;', 'String navigationScript=""; boolean navigating=false; String pendingNavigation=null; long analogNavAt=0; String analogNavDirection=""; float x=-1,y=-1; long downTime, lastProbe;')
rep('mode=getPreferences(0).getInt("mode",AUTO);','''mode=getPreferences(0).getInt("mode",AUTO);
  try(java.io.InputStream stream=getAssets().open("tv-nav.js");java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){byte[] b=new byte[4096];for(int n;(n=stream.read(b))>=0;)out.write(b,0,n);navigationScript=out.toString("UTF-8");}catch(Exception error){android.util.Log.e("ArcadeTV","Navigation unavailable",error);}''')
rep('nativeRetro.pageFinished(v,url);probe();','nativeRetro.pageFinished(v,url);if(trusted(url))v.evaluateJavascript(navigationScript,null);probe();')
rep('D-pad / stick moves pointer. A selects. Fire remote Menu opens controls.', 'D-pad moves focus and scrolls. Select opens. Menu changes controls.')
rep('boolean pointer(){return mode==POINTER||(mode==AUTO&&!retro);}', 'boolean pointer(){return mode==POINTER;}\n boolean focusNavigation(){return mode!=POINTER;}')
rep('if(pointer()&&b==1){goBack();return true;}', 'if((pointer()||mode==AUTO)&&b==1){goBack();return true;}')
rep('if(pointer()&&p==primary()&&b==0){forceCursor=true;click(down,1);}', '''if(pointer()&&p==primary()&&b==0){forceCursor=true;click(down,1);}
    if(mode==AUTO&&!retro&&p==primary()&&down){if(b==0&&e.getRepeatCount()==0)navigate("accept");else if(b>=12&&b<=15)navigate(direction(b));}''')
rep('if(b>=12&&b<=15){remote[b-12]=down;forceCursor=true;return true;}','''if(b>=12&&b<=15){if(focusNavigation()){if(down)navigate(direction(b));}else{remote[b-12]=down;forceCursor=true;}return true;}''')
rep('forceCursor=true;remoteClick=down;click(down,2);return true;', '''if(focusNavigation()){if(down&&e.getRepeatCount()==0)navigate("accept");}else{forceCursor=true;remoteClick=down;click(down,2);}return true;''')
rep('void step(){','''static String direction(int b){return b==12?"up":b==13?"down":b==14?"left":"right";}
 void navigate(String action){
  if(web==null||!trusted(web.getUrl())||navigationScript.isEmpty())return;
  if(navigating){if(!"accept".equals(action))pendingNavigation=action;return;}
  navigating=true;
  web.evaluateJavascript(navigationScript+"\\nJSON.stringify(window.__arcadeTvNavigate("+JSONObject.quote(action)+"))",raw->{
   navigating=false;
   try{
    Object v=new JSONArray("["+raw+"]").get(0);JSONObject r=new JSONObject(String.valueOf(v));
    if(r.optBoolean("tap")&&trusted(web.getUrl())){
     float oldX=x,oldY=y;x=(float)(r.getDouble("x")*web.getWidth());y=(float)(r.getDouble("y")*web.getHeight());click(true,3);click(false,3);x=oldX;y=oldY;
    }
   }catch(Exception ignored){}
   String next=pendingNavigation;pendingNavigation=null;if(next!=null&&active&&hasWindowFocus())navigate(next);
  });
 }
 void step(){''')
rep('if(pointer()&&p!=null){if(dx==0)dx=p.direction(15,14,0);if(dy==0)dy=p.direction(13,12,1);}', '''if(pointer()&&p!=null){if(dx==0)dx=p.direction(15,14,0);if(dy==0)dy=p.direction(13,12,1);}
  if(mode==AUTO&&!retro&&p!=null){
   float ax=p.axes[0],ay=p.axes[1];float hx=p.analog[15]-p.analog[14],hy=p.analog[13]-p.analog[12];
   if(hx!=0||hy!=0){ax=hx;ay=hy;}
   String d=Math.max(Math.abs(ax),Math.abs(ay))<.55f?"":Math.abs(ax)>Math.abs(ay)?(ax>0?"right":"left"):(ay>0?"down":"up");
   if(!d.isEmpty()&&(!d.equals(analogNavDirection)||now-analogNavAt>=180)){navigate(d);analogNavAt=now;}analogNavDirection=d;
  }''')
rep('cursor.setVisibility(pointer()||forceCursor?View.VISIBLE:View.INVISIBLE);','cursor.setVisibility(pointer()?View.VISIBLE:View.INVISIBLE);')
rep('void reset(){releaseOutputs();','void reset(){pendingNavigation=null;analogNavDirection="";releaseOutputs();')
rep('Auto controls (Emulator City / pointer)','Auto controls (D-pad focus / gamepad)')
p.write_text(s)
dest=main/'assets/tv-nav.js';dest.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(here/'tv-nav.js',dest)
# Existing preview signer was intentionally disposable. New package preserves
# installed 1.2.0 data. Do not reuse an existing package with a mismatched key.
gradle=root/'tv/build.gradle';s=gradle.read_text()
assert "applicationId 'app.familyarcade.tv.hybrid'" in s and "versionName '1.2.0-native-preview'" in s
s=s.replace("applicationId 'app.familyarcade.tv.hybrid'","applicationId 'app.familyarcade.tv.hybridnav'").replace("versionCode 3; versionName '1.2.0-native-preview'","versionCode 4; versionName '1.2.1-native-preview'")
gradle.write_text(s)
manifest=main/'AndroidManifest.xml';s=manifest.read_text();assert 'app.familyarcade.tv.hybrid.native-rom' in s
s=s.replace('app.familyarcade.tv.hybrid.native-rom','app.familyarcade.tv.hybridnav.native-rom')
manifest.write_text(s)
print("PASS TV focus navigation bundled; exact existing native engine retained")
