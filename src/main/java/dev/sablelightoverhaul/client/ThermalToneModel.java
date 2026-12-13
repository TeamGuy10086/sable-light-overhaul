package dev.sablelightoverhaul.client;

/** Scalar-only controls. Mean is the arithmetic mean, never a histogram or range statistic. */
public final class ThermalToneModel {
 public enum Channel { NONE, CONTRAST, OFFSET }
 public Channel channel=Channel.NONE;
 public double contrast=1,offset=0;
 public boolean autoOffset,autoGain;
 public record Tone(float gain,float bias){}
 public static double clamp(double x,double lo,double hi){return Math.max(lo,Math.min(hi,x));}
 public void select(Channel next){channel=channel==next?Channel.NONE:next;}
 public void toggleOffset(){autoOffset=!autoOffset;if(autoOffset)autoGain=false;}
 public void toggleGain(){autoGain=!autoGain;if(autoGain)autoOffset=false;}
 public void scroll(double steps){
  if(channel==Channel.NONE||!Double.isFinite(steps))return;
  autoGain=false;
  if(channel==Channel.CONTRAST)contrast=clamp(contrast*Math.pow(1.05,steps),.25,4);
  else offset=clamp(offset+steps*.01,-.5,.5);
 }
 public Tone coefficients(double mean){
  mean=clamp(Double.isFinite(mean)?mean:.25,0,1);
  if(autoGain)return new Tone((float)clamp(.18/Math.max(.03,mean),.5,3),0);
  return new Tone((float)contrast,(float)(offset+(autoOffset?(1-contrast)*mean:0)));
 }
 public boolean needsMean(){return autoOffset||autoGain;}
}
