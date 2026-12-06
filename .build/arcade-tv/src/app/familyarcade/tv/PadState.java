package app.familyarcade.tv;
final class PadState {
 final int index; final String name;
 final float[] keys=new float[17], axes=new float[4], analog=new float[17];
 PadState(int index,String name){this.index=index;this.name=name;}
 float button(int i){return Math.max(keys[i],analog[i]);}
 static float clamp(float value,float lo,float hi){return Float.isNaN(value)?0:Math.max(lo,Math.min(hi,value));}
 static float trigger(float value,float min){return clamp(min<-.5f?(value+1f)/2f:value,0,1);}
 void hat(float x,float y){analog[12]=y<-.5f?1:0;analog[13]=y>.5f?1:0;analog[14]=x<-.5f?1:0;analog[15]=x>.5f?1:0;}
 void clear(){java.util.Arrays.fill(keys,0);java.util.Arrays.fill(analog,0);java.util.Arrays.fill(axes,0);}
 float direction(int positive,int negative,int axis){float d=button(positive)-button(negative);return d!=0?d:(Math.abs(axes[axis])>.24f?axes[axis]:0);}
}
