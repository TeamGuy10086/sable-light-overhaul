package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.lighting.SourceAnchor;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Converts a Sable plot hit back into the same world ray used to query it. */
public final class ExplosionSurfaceFloor {
 private ExplosionSurfaceFloor(){}
 public static double below(Level level,Vec3 from,double distance){
  if(!Double.isFinite(distance)||distance<=0||!level.hasChunkAt(BlockPos.containing(from)))return Double.NaN;
  Vec3 end=from.add(0,-distance,0);
  var hit=level.clip(new ClipContext(from,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,Minecraft.getInstance().player));
  if(hit.getType()==HitResult.Type.MISS)return Double.NaN;
  Vec3 point=hit.getLocation(),normal=Vec3.atLowerCornerOf(hit.getDirection().getNormal());
  try{
   var anchor=SourceAnchor.capture(level,hit.getBlockPos());
   if(anchor.ship()!=null){
    Vec3 world=anchor.world(level,hit.getBlockPos(),point),tip=anchor.world(level,hit.getBlockPos(),point.add(normal));
    if(world!=null&&tip!=null){
     double converted=checkedFloor(from,end,world,tip.subtract(world).normalize());
     if(Double.isFinite(converted))return converted;
    }
   }
  }catch(LinkageError|RuntimeException unavailable){
   // A disappearing body or optional Sable linkage must not move the effect into its storage plot.
  }
  // Also accepts integrations that already return a world-space hit. Invalid storage coordinates
  // are rejected even if the optional body API is unavailable.
  return checkedFloor(from,end,point,normal);
 }
 public static double checkedFloor(Vec3 start,Vec3 end,Vec3 point,Vec3 normal){
  if(point==null||normal==null||!Double.isFinite(point.lengthSqr())||!Double.isFinite(normal.lengthSqr())||normal.y<.5)return Double.NaN;
  double epsilon=.02;
  if(Math.abs(point.x-start.x)>epsilon||Math.abs(point.z-start.z)>epsilon
    ||point.y>start.y+epsilon||point.y<end.y-epsilon)return Double.NaN;
  return point.y;
 }
}
