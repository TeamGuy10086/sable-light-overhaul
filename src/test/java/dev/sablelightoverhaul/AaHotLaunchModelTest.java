package dev.sablelightoverhaul;
import dev.sablelightoverhaul.api.ClientMissileLaunchApi.*;
import dev.sablelightoverhaul.api.ClientLauncherVentApi;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AaHotLaunchModelTest {
 @Test void boostContractsToStableLengthWithoutLateReplay(){
  double last=Double.POSITIVE_INFINITY;
  for(int i=0;i<100;i++){var p=new HotLaunchProfile(5.8,2,.6,i*.01);double value=AaHotLaunchModel.length(p);assertTrue(value<=last+1e-9);assertTrue(value>=2);last=value;}
  assertEquals(5.8,AaHotLaunchModel.length(new HotLaunchProfile(5.8,2,.6,0)));assertEquals(2,AaHotLaunchModel.length(new HotLaunchProfile(5.8,2,.6,2)));
  assertFalse(AaHotLaunchModel.mouthVisible(new HotLaunchProfile(5.8,2,.6,2)));
 }
 @Test void oldConstructorsDoNotEnableHotLaunch(){
  var v=new Vec3(0,0,1);assertNull(new Frame(Vec3.ZERO,v,.34,1,true).hotProfile());assertNull(new Frame(Vec3.ZERO,v,.34,1,true,null).hotProfile());
  assertFalse(new ClientLauncherVentApi.JetProfile(8,96,3,4,new Vec3(0,1,0)).hotExhaust());
 }
 @Test void gasArrivesThenSpreadsAlongTheProvidedSurface(){
  double time=AaHotLaunchModel.arrival(96,8);assertEquals(8,LauncherVentModel.profileTravel(time,96,8),1e-7);
  for(var n:new Vec3[]{new Vec3(0,1,0),new Vec3(.4,.8,.2).normalize()}){
   var spread=AaHotLaunchModel.groundSpread(n.scale(-1),new Vec3(1,0,0),n);assertEquals(0,spread.dot(n),1e-9);assertEquals(1,spread.length(),1e-9);
  }
 }
 @Test void reservedMaterialByteCannotCollideWithLegacyGunOrTank(){
  for(int kind=0;kind<2;kind++)for(int samples=8;samples<=24;samples++){int blue=(int)(((kind*32+samples)/64f)*255);assertTrue(blue/255f<.91f);}
  assertTrue(239/255f>.91f);
 }
}
