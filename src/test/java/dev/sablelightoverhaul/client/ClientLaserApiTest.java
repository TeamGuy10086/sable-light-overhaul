package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.api.ClientLaserApi;
import dev.sablelightoverhaul.lighting.SourceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClientLaserApiTest {
 @Test void radiusIsCallerOwnedAndDirectionsAreNormalized(){
  var anchor=new SourceAnchor(null,BlockPos.ZERO);
  for(double radius:new double[]{.1,.6,.9,2.5}){
   var frame=new ClientLaserApi.Frame(anchor,Vec3.ZERO,new Vec3(0,0,5),96,radius,true,null);
   assertEquals(radius,frame.radius());
   assertEquals(new Vec3(0,0,1),frame.direction());
  }
  assertThrows(IllegalArgumentException.class,()->new ClientLaserApi.Frame(anchor,Vec3.ZERO,Vec3.ZERO,96,.6,true,null));
  assertThrows(IllegalArgumentException.class,()->new ClientLaserApi.Frame(anchor,Vec3.ZERO,new Vec3(1,0,0),Double.NaN,.6,true,null));
 }
 @Test void apertureKeepsAxialEndpointsAndChangesOnlyWorldRadius(){
  var start=new Vec3(12,3,7);
  var material=new LaserTestRenderer.Material(0,0,0).aperture(start,new Vec3(1,0,0),.6/.9);
  assertEquals(start,material.position(start));
  assertEquals(start.add(96,0,0),material.position(start.add(96,0,0)));
  assertTrue(material.position(start.add(30,.9,0)).distanceTo(start.add(30,.6,0))<1e-8);
 }
 @Test void shutdownHasAProgressiveTail(){
  assertEquals(1,LaserTestRenderer.shutdownEnergy(-1,.5f));
  assertEquals(1,LaserTestRenderer.shutdownEnergy(0,0));
  assertEquals(.5,LaserTestRenderer.shutdownEnergy(3,.5f));
  assertEquals(0,LaserTestRenderer.shutdownEnergy(7,0));
 }
 @Test void radiusAlsoControlsCollisionSamples(){
  var anchor=new SourceAnchor(null,BlockPos.ZERO);
  var contact=PlasmaImpact.Contact.of(anchor,Vec3.ZERO,new Vec3(0,1,0),new Vec3(0,-1,0));
  for(double radius:new double[]{.3,.6,1.8}){
   var end=PlasmaBeamEnd.prepare(contact,(p,axis,max)->max,radius);
   assertTrue(end.streams().stream().allMatch(s->Math.hypot(s.start().x,s.start().z)<=radius+1e-7));
  }
 }

 @Test void chargingCannotProduceTheMainBeamAndLegacyFramesRemainFullPower(){
  var anchor=new SourceAnchor(null,BlockPos.ZERO);
  var charge=new ClientLaserApi.Frame(anchor,Vec3.ZERO,new Vec3(0,0,1),96,.6,true,null,ClientLaserApi.Phase.CHARGING,.8);
  assertEquals(0,charge.beamPower());
  assertEquals(.8,charge.power());
  var legacy=new ClientLaserApi.Frame(anchor,Vec3.ZERO,new Vec3(0,0,1),96,.6,true,null);
  assertEquals(1,legacy.beamPower());
  var active=new ClientLaserApi.Frame(anchor,Vec3.ZERO,new Vec3(0,0,1),96,.6,true,null,ClientLaserApi.Phase.ACTIVE,.5);
  assertEquals(.5,active.beamPower());
 }

 @Test void contactLightFollowsBeamRadiusAndPower(){
  assertEquals(6,LaserTestRenderer.impactLightRadius(.9));
  assertEquals(4,LaserTestRenderer.impactLightRadius(.6));
  assertEquals(0,LaserTestRenderer.impactLightIntensity(0));
  assertEquals(15,LaserTestRenderer.impactLightIntensity(1));
  assertEquals(8,LaserTestRenderer.impactLightIntensity(.5));
 }
}
