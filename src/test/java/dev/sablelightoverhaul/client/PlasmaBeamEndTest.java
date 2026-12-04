package dev.sablelightoverhaul.client;
import dev.sablelightoverhaul.lighting.SourceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PlasmaBeamEndTest {
 @Test void halfObstacleProducesSeparateStoppedAndContinuingStreams(){
  var contact=PlasmaImpact.Contact.of(new SourceAnchor(null,BlockPos.ZERO),Vec3.ZERO,new Vec3(0,1,0),new Vec3(0,-1,0));
  var mesh=PlasmaBeamEnd.prepare(contact,(start,axis,max)->start.x>=0?PlasmaBeamEnd.OVERLAP:max);
  assertTrue(mesh.streams().stream().anyMatch(s->s.hit()&&s.length()==PlasmaBeamEnd.OVERLAP));
  assertTrue(mesh.streams().stream().anyMatch(s->!s.hit()&&s.length()==PlasmaBeamEnd.OVERLAP+3));
  assertTrue(mesh.streams().size()<100);
 }
 @Test void centralHolePreservesForwardCoreInsteadOfCreatingACap(){
  var contact=PlasmaImpact.Contact.of(new SourceAnchor(null,BlockPos.ZERO),Vec3.ZERO,new Vec3(0,1,0),new Vec3(0,-1,0));
  var mesh=PlasmaBeamEnd.prepare(contact,(start,axis,max)->Math.hypot(start.x,start.z)<.3?max:PlasmaBeamEnd.OVERLAP);
  assertTrue(mesh.streams().stream().filter(s->Math.hypot(s.start().x,s.start().z)<.3).allMatch(s->!s.hit()));
 }

 @Test void shaderDepthGridUsesTheSameIndependentEndLengths(){
  var contact=PlasmaImpact.Contact.of(new SourceAnchor(null,BlockPos.ZERO),Vec3.ZERO,new Vec3(0,1,0),new Vec3(0,-1,0));
  var end=PlasmaBeamEnd.prepare(contact,(start,axis,max)->start.x>=0?2.2:max);
  float[] atlas=new float[44*11];
  end.depthGrid(atlas,2);
  boolean stopped=false,open=false;
  for(int y=0;y<11;y++)for(int x=0;x<11;x++){
   float depth=atlas[y*44+22+x];
   assertTrue(Math.abs(depth-2.2)<1e-5||Math.abs(depth-5.2)<1e-5);
   stopped|=depth<3;open|=depth>5;
  }
  assertTrue(stopped&&open);
  assertEquals(0,atlas[0]);
 }
}
