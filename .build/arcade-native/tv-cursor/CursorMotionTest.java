package app.familyarcade.tv;
final class CursorMotionTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 static float length(float[] xy){return (float)Math.hypot(xy[0],xy[1]);}
 public static void main(String[] args){
  check(CursorMotion.pointer(0,false));check(!CursorMotion.pointer(0,true));check(CursorMotion.direct(0,true));
  check(CursorMotion.direct(3,true));check(!CursorMotion.pointer(3,false));check(!CursorMotion.direct(1,true));check(CursorMotion.pointer(1,true));
  check(CursorMotion.toggle(0,false)==3);check(CursorMotion.toggle(3,false)==0);check(CursorMotion.toggle(0,true)==0);check(CursorMotion.toggle(2,false)==2);
  check(length(CursorMotion.movement(.1f,.1f,0,0,1280,16))==0);
  check(length(CursorMotion.movement(.4f,0,0,0,1280,16))<length(CursorMotion.movement(1,0,0,0,1280,16)));
  float[] a=CursorMotion.movement(1,1,0,0,1280,16),b=CursorMotion.movement(1,0,0,0,1280,16);
  check(Math.abs(length(a)-length(b))<.01f);check(a[0]>0&&a[1]>0);
  float[] d=CursorMotion.movement(1,1,0,-1,1280,16);check(d[0]==0&&d[1]<0);check(length(d)<length(b));
  check(length(CursorMotion.movement(1,0,0,0,1280,500))==length(CursorMotion.movement(1,0,0,0,1280,50)));
  check(length(CursorMotion.movement(Float.NaN,Float.POSITIVE_INFINITY,0,0,1280,16))==0);
  check(CursorMotion.scroll(.1f)==0);check(CursorMotion.scroll(-1)<0&&CursorMotion.scroll(1)>CursorMotion.scroll(.5f));
  check(CursorMotion.clamp(-20,1280)==1&&CursorMotion.clamp(5000,1280)==1278);
  System.out.println("PASS cursor mode isolation, toggle, analog acceleration, diagonal normalization, D-pad, timing, scroll and bounds");
 }
}
