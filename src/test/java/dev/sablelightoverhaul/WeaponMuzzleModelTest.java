package dev.sablelightoverhaul;
import dev.sablelightoverhaul.api.ClientWeaponMuzzleApi.*;
import net.minecraft.world.phys.Vec3;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class WeaponMuzzleModelTest {
 @Test void poseUsesTheRealWeaponRollAndFourJetsMakeASymmetricForwardX(){
  var p=new Pose(Vec3.ZERO,new Vec3(0,0,3),new Vec3(2,2,1));
  assertEquals(0,p.axis().dot(p.up()),1e-10);assertEquals(1,p.up().length(),1e-10);
  var sum=Vec3.ZERO;
  for(int i=0;i<4;i++){var jet=WeaponMuzzleModel.jet(p,i);assertTrue(jet.dot(p.axis())>.5);sum=sum.add(jet);assertEquals(1,jet.length(),1e-10);}
  assertEquals(0,sum.cross(p.axis()).length(),1e-10);
  assertTrue(WeaponMuzzleModel.jet(p,0).subtract(p.axis().scale(WeaponMuzzleModel.jet(p,0).dot(p.axis()))).normalize().dot(p.up())>.7);
 }
 @Test void ringIsInTheMuzzlePlaneAndDoesNotFaceTheCameraAsASphere(){
  var center=new Vec3(0,0,5);var normal=new Vec3(0,0,1);
  assertEquals(5,WeaponMuzzleModel.planeHit(center,normal,new Vec3(0,0,1)),1e-10);
  assertEquals(5,WeaponMuzzleModel.planeHit(center,normal.scale(-1),new Vec3(0,0,1)),1e-10);
  assertEquals(-1,WeaponMuzzleModel.planeHit(center,normal,new Vec3(1,0,0)));
  assertEquals(-1,WeaponMuzzleModel.planeHit(center,normal,new Vec3(0,0,-1)));
 }
 @Test void profilesHaveDifferentBoundedRingsAndGroundProfileCannotProduceAaSmoke(){
  assertEquals(1.25,Profile.AA_HEAVY_AUTOCANNON.radius(.180668),1e-10);
  assertEquals(3.3,Profile.GROUND_MAIN_CANNON.radius(.269496),1e-10);
  assertEquals(0,Profile.GROUND_MAIN_CANNON.smokeCount);
  assertEquals(12,Profile.AA_HEAVY_AUTOCANNON.smokeCount);
  assertEquals(0,WeaponMuzzleModel.ringRadius(3,.0,.3));assertEquals(3,WeaponMuzzleModel.ringRadius(3,.3,.3));
  assertEquals(0,WeaponMuzzleModel.fade(.3,.3));
 }
 @Test void refractionKernelHasNoColourOrSamplerAndUsesFinitePlaneDepthChecks()throws Exception{
  String shader=Files.readString(Path.of("patch/source/slo_muzzle_ring.glsl"));
  assertFalse(shader.contains("sampler"));assertFalse(shader.contains("vec4("));
  assertTrue(shader.contains("t>=scene_t"));assertTrue(shader.contains("dot(ray,normal_width.xyz)"));
  assertTrue(shader.contains("return displacement;"));
 }
}
