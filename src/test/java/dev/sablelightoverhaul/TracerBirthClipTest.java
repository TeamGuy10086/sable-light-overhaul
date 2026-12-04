package dev.sablelightoverhaul;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TracerBirthClipTest{
 @Test void firstMetreIsCroppedAndHeadIsUnchanged(){
  Vec3 origin=new Vec3(10,20,30),a=origin.add(0,0,.1),b=origin.add(0,0,2);
  double t=TracerBirthClip.start(a,b,origin,.92);
  assertEquals(.92,a.lerp(b,t).distanceTo(origin),1e-9);assertEquals(origin.add(0,0,2),b);
  assertEquals(1,TracerBirthClip.start(origin,origin.add(0,0,.5),origin,.92));
 }
 @Test void lateUnknownOriginAndPastLaunchKeepLegacyGeometry(){
  assertEquals(0,TracerBirthClip.start(Vec3.ZERO,new Vec3(5,0,0),null,1));
  assertEquals(0,TracerBirthClip.start(new Vec3(2,0,0),new Vec3(30,0,0),Vec3.ZERO,1));
 }
 @Test void rotatedLaunchAndSlowFrameHaveSameBoundary(){
  Vec3 axis=new Vec3(2,-3,4).normalize(),origin=new Vec3(-12,4,5);
  double t=TracerBirthClip.start(origin,origin.add(axis.scale(30)),origin,1);
  assertEquals(1,origin.lerp(origin.add(axis.scale(30)),t).distanceTo(origin),1e-9);
 }
}
