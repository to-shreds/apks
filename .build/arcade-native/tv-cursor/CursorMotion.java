package app.familyarcade.tv;
final class CursorMotion {
 static final float DEAD=.24f;
 static boolean direct(int mode,boolean retro){return retro&&(mode==0||mode==3);}
 static boolean pointer(int mode,boolean retro){return mode==1||(mode==0&&!retro);}
 static int toggle(int mode,boolean retro){return direct(mode,retro)||mode==2?mode:pointer(mode,retro)?3:0;}
 static float finite(float v){return Float.isNaN(v)||Float.isInfinite(v)?0:Math.max(-1,Math.min(1,v));}
 static float[] movement(float ax,float ay,float dx,float dy,int width,long elapsed){
  ax=finite(ax);ay=finite(ay);dx=finite(dx);dy=finite(dy);
  float mag=(float)Math.hypot(ax,ay), speed=0,ux=0,uy=0;
  if(dx!=0||dy!=0){float d=(float)Math.hypot(dx,dy);ux=dx/d;uy=dy/d;speed=.28f;}
  else if(mag>DEAD){ux=ax/mag;uy=ay/mag;float q=(Math.min(1,mag)-DEAD)/(1-DEAD);speed=.08f*q+.92f*q*q;}
  float distance=Math.max(300,width*.88f)*Math.max(0,Math.min(50,elapsed))/1000f*speed;
  return new float[]{ux*distance,uy*distance};
 }
 static float scroll(float axis){axis=finite(axis);float mag=Math.abs(axis);return mag<=DEAD?0:Math.copySign(.25f+2.75f*(mag-DEAD)/(1-DEAD),axis);}
 static float clamp(float v,int length){return Math.max(1,Math.min(length-2,v));}
}
