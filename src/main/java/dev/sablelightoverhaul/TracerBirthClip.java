package dev.sablelightoverhaul;
import net.minecraft.world.phys.Vec3;
/** Clip a segment against a known launch sphere; returned fraction trims the tail, never moves the head. */
public final class TracerBirthClip {
 private TracerBirthClip(){}
 public static double start(Vec3 a,Vec3 b,Vec3 origin,double radius){
  if(origin==null||radius<=0)return 0;
  double r2=radius*radius;
  if(a.distanceToSqr(origin)>=r2)return 0;
  if(b.distanceToSqr(origin)<=r2)return 1;
  Vec3 d=b.subtract(a),p=a.subtract(origin);double aa=d.lengthSqr();
  if(aa<1e-16)return 1;
  double dot=p.dot(d),disc=dot*dot-aa*(p.lengthSqr()-r2);
  return Math.clamp((-dot+Math.sqrt(Math.max(0,disc)))/aa,0,1);
 }
}
