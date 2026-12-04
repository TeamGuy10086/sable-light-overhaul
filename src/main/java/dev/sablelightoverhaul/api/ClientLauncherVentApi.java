package dev.sablelightoverhaul.api;
import dev.sablelightoverhaul.client.LauncherVentClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
/** Independent CLIENT-THREAD launcher backblast, triggered at tube exit, not missile engine ignition. */
public final class ClientLauncherVentApi {
 public static final int VERSION=3;
 private ClientLauncherVentApi(){}
 /** WORLD tube-tail exterior point and outward exhaust direction. Diameter is the FULL vent opening. */
 public record Frame(Vec3 origin,Vec3 direction,double diameter,double power,boolean emitting,JetProfile profile){
  public Frame(Vec3 origin,Vec3 direction,double diameter,double power,boolean emitting){this(origin,direction,diameter,power,emitting,null);}
  public Frame {
   check(origin);check(direction);
   if(!Double.isFinite(direction.lengthSqr())||direction.lengthSqr()<1e-8||!Double.isFinite(diameter)||diameter<.02||diameter>8
      ||!Double.isFinite(power)||power<0||power>2)throw new IllegalArgumentException("vent geometry/power");
   direction=direction.normalize();
  }
 }
 /** Optional launcher-specific motion. All units are world blocks/seconds; null normal means no surface. */
 public record JetProfile(double reachDistance,double initialSpeed,double smokeScale,double lifeSeconds,Vec3 groundNormal,boolean hotExhaust){
  public JetProfile(double reachDistance,double initialSpeed,double smokeScale,double lifeSeconds,Vec3 groundNormal){this(reachDistance,initialSpeed,smokeScale,lifeSeconds,groundNormal,false);}
  public JetProfile {
   if(!Double.isFinite(reachDistance)||reachDistance<.1||reachDistance>64||!Double.isFinite(initialSpeed)||initialSpeed<.1||initialSpeed>128
      ||!Double.isFinite(smokeScale)||smokeScale<.25||smokeScale>4||!Double.isFinite(lifeSeconds)||lifeSeconds<.25||lifeSeconds>8)
     throw new IllegalArgumentException("vent profile");
   if(groundNormal!=null){check(groundNormal);if(groundNormal.lengthSqr()<1e-8||!Double.isFinite(groundNormal.lengthSqr()))throw new IllegalArgumentException("vent ground normal");groundNormal=groundNormal.normalize();}
  }
 }
 @FunctionalInterface public interface Source {Frame sample(ClientLevel level,float partialTick);}
 private static void check(Vec3 v){if(v==null||!Double.isFinite(v.x)||!Double.isFinite(v.y)||!Double.isFinite(v.z))throw new IllegalArgumentException("nonfinite vent pose");}
 /** True claims the shot even when budget/distance culled or duplicated. Repeating an ID never extends it.
  * False means unavailable: callers may use a bounded native fallback once. Duration is seconds (.05..2). */
 public static boolean fire(ClientLevel level,Object stableShotId,long seed,double durationSeconds,Source source){
  if(stableShotId==null||source==null||!Double.isFinite(durationSeconds)||durationSeconds<.05||durationSeconds>2)throw new IllegalArgumentException("vent shot/duration");
  return LauncherVentClient.fire(level,stableShotId,seed,durationSeconds,source);
 }
 /** Ends new emission and fades the attached jet; detached smoke always survives independently. */
 public static void stop(ClientLevel level,Object stableShotId){LauncherVentClient.stop(level,stableShotId);}
}
