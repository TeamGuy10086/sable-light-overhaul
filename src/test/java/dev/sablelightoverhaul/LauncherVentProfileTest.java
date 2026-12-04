package dev.sablelightoverhaul;
import dev.sablelightoverhaul.api.ClientLauncherVentApi.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LauncherVentProfileTest {
 @Test void fiveArgumentFrameKeepsLegacyMotionAndGeometry(){
  var f=new Frame(Vec3.ZERO,new Vec3(0,-1,0),.426,1,true);
  assertNull(f.profile());
  assertEquals(LauncherVentModel.jetLength(.426,1),LauncherVentModel.jetLength(f));
  assertEquals(-Math.expm1(-3.2*.5)/3.2,LauncherVentModel.travel(.5));
 }
 @Test void aaCanReachItsSurfaceAndAxialMotionStopsThere(){
  for(double distance:new double[]{1,7,14,32,64}){
   assertEquals(distance,LauncherVentModel.profileTravel(3.8,48*.85,distance),1e-9);
   assertEquals(distance,LauncherVentModel.profileTravel(100,48,distance),1e-9);
   assertEquals(0,LauncherVentModel.profileTravel(0,48,distance));
   double prior=0;
   for(int i=1;i<100;i++){double d=LauncherVentModel.profileTravel(i*.05,48,distance);assertTrue(d>=prior&&d<=distance);prior=d;}
  }
  assertTrue(LauncherVentModel.profileTravel(.25,48,14)>LauncherVentModel.travel(.25)*1.1808*18);
 }
 @Test void halfSpaceWorksOnInclinedAndMovingSourceSnapshotsWithoutChangingTangentialMotion(){
  for(var normal:new Vec3[]{new Vec3(0,1,0),new Vec3(1,2,3).normalize()}){
   var hit=new Vec3(20,30,40);var inside=hit.subtract(normal.scale(2));
   var fixed=LauncherVentModel.aboveSurface(inside,hit,normal);
   assertEquals(.025,fixed.subtract(hit).dot(normal),1e-9);
   assertEquals(0,fixed.subtract(inside).cross(normal).length(),1e-9);
   var outside=hit.add(normal);assertEquals(outside,LauncherVentModel.aboveSurface(outside,hit,normal));
  }
  assertEquals(Vec3.ZERO,LauncherVentModel.aboveSurface(Vec3.ZERO,Vec3.ZERO,null));
 }
 @Test void profileDoesNotFakeTheRealOpeningOrCreateAnUnlimitedAttachedTube(){
  var p=new JetProfile(14,48,1.7,4,new Vec3(0,8,0));
  var f=new Frame(new Vec3(1,2,3),new Vec3(0,-1,-1),1.1808,2,true,p);
  assertEquals(1.1808,f.diameter());assertEquals(new Vec3(0,1,0),p.groundNormal());
  assertEquals(LauncherVentModel.jetLength(1.1808,2)*2,LauncherVentModel.jetLength(f));
  assertThrows(IllegalArgumentException.class,()->new JetProfile(65,48,1.7,4,null));
  assertThrows(IllegalArgumentException.class,()->new JetProfile(14,Double.NaN,1.7,4,null));
 }
}
