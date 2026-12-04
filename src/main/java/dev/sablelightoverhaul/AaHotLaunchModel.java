package dev.sablelightoverhaul;
import dev.sablelightoverhaul.api.ClientMissileLaunchApi.HotLaunchProfile;
import net.minecraft.world.phys.Vec3;
/** World blocks and seconds. Explicit profile only; never changes old missile/vent formulas. */
public final class AaHotLaunchModel {
 private AaHotLaunchModel(){}
 public static double length(HotLaunchProfile p){double t=Math.clamp((p.ageSeconds()/p.boostSeconds()-.2)/.8,0,1);return p.boostLength()+(p.sustainLength()-p.boostLength())*t*t*(3-2*t);}
 public static double width(double diameter,double length){return diameter*.55+length*.08;}
 public static boolean mouthVisible(HotLaunchProfile p){return p.ageSeconds()<=p.boostSeconds();}
 public static double arrival(double speed,double reach){double drag=Math.min(1.6,speed/(reach*1.25));return -Math.log1p(-reach*drag/speed)/drag;}
 public static Vec3 groundSpread(Vec3 incoming,Vec3 random,Vec3 normal){
  var tangent=incoming.subtract(normal.scale(incoming.dot(normal)));var side=random.subtract(normal.scale(random.dot(normal)));
  if(side.lengthSqr()<1e-8){var fallback=Math.abs(normal.y)>.9?new Vec3(1,0,0):new Vec3(0,1,0);side=fallback.subtract(normal.scale(fallback.dot(normal)));}
  var sum=tangent.normalize().scale(.65).add(side.normalize().scale(.75));return sum.lengthSqr()<1e-8?side.normalize():sum.normalize();
 }
}
