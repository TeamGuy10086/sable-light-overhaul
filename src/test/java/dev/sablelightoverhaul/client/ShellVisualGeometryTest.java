package dev.sablelightoverhaul.client;
import dev.sablelightoverhaul.HostileShellPayload;
import dev.sablelightoverhaul.HostileShellPayload.Model;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ShellVisualGeometryTest {
 @Test void rendererOrChannelAloneCannotSuppressAnotherModelsFallback(){
  assertFalse(ShellVisualGeometry.canClaim(Model.DRAKE_HE,Model.DRAKE_HE,false,true,true));
  assertFalse(ShellVisualGeometry.canClaim(Model.DRAKE_HE,Model.HE_203,true,true,true));
  assertFalse(ShellVisualGeometry.canClaim(Model.DRAKE_HE,Model.DRAKE_HE,true,false,true));
  assertFalse(ShellVisualGeometry.canClaim(Model.DRAKE_HE,Model.DRAKE_HE,true,true,false));
  assertTrue(ShellVisualGeometry.canClaim(Model.DRAKE_HE,Model.DRAKE_HE,true,true,true));
 }
 @Test void authoredRearAnchorsRotateWithTheProjectileWithoutMovingAuthoritativeCenter(){
  var center=new Vec3(100,35,-22);
  for(var model:new Model[]{Model.DRAKE_HE,Model.DRAKE_AP})for(var axis:new Vec3[]{new Vec3(1,0,0),new Vec3(0,1,0),new Vec3(0,0,-1),new Vec3(2,3,-4)}){
   var tail=ShellVisualGeometry.tail(model,center,axis);
   assertEquals(model==Model.DRAKE_HE?1.5431:.472146,center.distanceTo(tail),1e-10);
   assertEquals(1,center.subtract(tail).normalize().dot(axis.normalize()),1e-10);
   assertEquals(new Vec3(100,35,-22),center);
  }
  assertEquals(center,ShellVisualGeometry.tail(Model.HE_203,center,new Vec3(1,0,0)));
  assertEquals(center,ShellVisualGeometry.tail(Model.DRAKE_HE,center,Vec3.ZERO));
 }
 @Test void controlledCarrierKeepsTheExistingWireIdentityDomain(){
  var session=UUID.fromString("11111111-2222-3333-4444-555555555555");
  var expected=UUID.nameUUIDFromBytes(("drake-kinetic/"+session+"/7").getBytes(java.nio.charset.StandardCharsets.UTF_8));
  assertEquals(expected,HostileShellPayload.controlledId(session,7));
  assertNotEquals(expected,UUID.nameUUIDFromBytes(("sablehealthbar:controlled/"+session+"/7").getBytes(java.nio.charset.StandardCharsets.UTF_8)));
 }
 @Test void nativeCbcRearUsesAuthoredBlockLengthAndVisibleSpriteBounds(){
  var side=new Vec3(1,0,0);var up=new Vec3(0,1,0);
  assertEquals(0,ShellVisualGeometry.rear(null,side,side,up));
  assertEquals(.5,ShellVisualGeometry.rear("createbigcannons:he_shell",side,side,up));
  assertEquals(.125,ShellVisualGeometry.rear("createbigcannons:ap_autocannon",side,side,up));
  assertEquals(0,ShellVisualGeometry.rear("createbigcannons:flak_autocannon",new Vec3(0,0,1),side,up));
  assertEquals(.125*Math.sqrt(2),ShellVisualGeometry.rear("createbigcannons:ap_autocannon",new Vec3(1,1,0),side,up),1e-9);
 }
}
