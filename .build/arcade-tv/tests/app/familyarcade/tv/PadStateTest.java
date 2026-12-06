package app.familyarcade.tv;
public final class PadStateTest {
 static void check(boolean yes){if(!yes)throw new AssertionError();}
 public static void main(String[] args){
  PadState a=new PadState(0,"first"),b=new PadState(1,"second");
  a.keys[0]=1;check(a.button(0)==1&&b.button(0)==0);
  a.hat(-1,-1);check(a.button(12)==1&&a.button(14)==1&&a.button(13)==0);
  a.keys[12]=1;a.hat(0,0);check(a.button(12)==1);a.keys[12]=0;check(a.button(12)==0);
  a.axes[0]=.1f;check(a.direction(15,14,0)==0);a.axes[0]=.7f;check(a.direction(15,14,0)==.7f);
  a.keys[14]=1;check(a.direction(15,14,0)==-1);
  check(PadState.trigger(-1,-1)==0&&PadState.trigger(1,-1)==1&&PadState.trigger(.5f,0)==.5f);
  a.clear();check(a.button(0)==0&&a.direction(15,14,0)==0&&a.axes[0]==0);
  check(PadState.clamp(Float.NaN,-1,1)==0);System.out.println("PASS native controller state isolation, hats, triggers, deadzone and reset");
 }
}
