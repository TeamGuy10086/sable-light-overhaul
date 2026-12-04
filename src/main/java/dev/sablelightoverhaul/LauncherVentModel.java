package dev.sablelightoverhaul;
/** Seconds and world blocks. Independent from missile ignition, trail and launcher mechanics. */
public final class LauncherVentModel {
 private LauncherVentModel(){}
 public static final double FADE=.10;
 public static double travel(double seconds){return -Math.expm1(-3.2*Math.max(0,seconds))/3.2;}
 public static double radius(double seconds){return .20+1.15*(-Math.expm1(-1.25*Math.max(0,seconds)));}
 public static double opacity(double seconds,double life){
  double t=Math.clamp(seconds/Math.max(.1,life),0,1),out=Math.clamp((t-.45)/.55,0,1);
  return (.45+.55*Math.clamp(seconds/.06,0,1))*.78*(1-out*out*(3-2*out));
 }
 public static double jetLength(double diameter,double power){return diameter*(2.2+1.4*Math.sqrt(Math.max(0,power)));}
 /** A terminal range beyond the requested reach guarantees finite arrival, then axial motion stops. */
 public static double profileTravel(double seconds,double initialSpeed,double reach){
  double drag=Math.min(1.6,initialSpeed/(reach*1.25));
  return Math.min(reach,initialSpeed*(-Math.expm1(-drag*Math.max(0,seconds)))/drag);
 }
 public static net.minecraft.world.phys.Vec3 aboveSurface(net.minecraft.world.phys.Vec3 at,net.minecraft.world.phys.Vec3 point,net.minecraft.world.phys.Vec3 normal){
  if(normal==null)return at;
  double depth=at.subtract(point).dot(normal);return depth<.025?at.add(normal.scale(.025-depth)):at;
 }
 public static double jetLength(dev.sablelightoverhaul.api.ClientLauncherVentApi.Frame frame){return jetLength(frame,frame.power());}
 public static double jetLength(dev.sablelightoverhaul.api.ClientLauncherVentApi.Frame frame,double power){
  double base=jetLength(frame.diameter(),power);return frame.profile()==null?base:frame.profile().hotExhaust()?frame.profile().reachDistance():Math.min(frame.profile().reachDistance(),base*2);
 }
 public static int smokePerTick(double power){return Math.min(6,3+(int)Math.ceil(2*Math.max(0,power)));}
 public static final class State {
  private final double start,end;private double stopped=Double.POSITIVE_INFINITY;private long emissionTick=Long.MIN_VALUE;
  public State(double start,double duration){this.start=start;end=start+duration;}
  public double age(double now){return Math.max(0,now-start);}
  public boolean emitting(double now){return now<Math.min(end,stopped);}
  public boolean claimEmission(double now,long tick){if(!emitting(now)||emissionTick==tick)return false;emissionTick=tick;return true;}
  public void stop(double now){stopped=Math.min(stopped,Math.max(start,now));}
  public double energy(double now){double t=Math.clamp((now-Math.min(end,stopped))/FADE,0,1);return 1-t*t*(3-2*t);}
  public boolean finished(double now){return now>=Math.min(end,stopped)+FADE;}
 }
}
