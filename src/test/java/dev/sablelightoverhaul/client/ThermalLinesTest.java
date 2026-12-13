package dev.sablelightoverhaul.client;
import org.junit.jupiter.api.*;
import net.minecraft.world.phys.Vec3;
import static org.junit.jupiter.api.Assertions.*;
class ThermalLinesTest {
 @BeforeEach void reset(){ThermalLines.clear();}
 @AfterEach void cleanup(){ThermalLines.clear();}
 @Test void equalIdsReplaceAndDrainDoesNotRetain(){
  assertTrue(ThermalLines.offer("one",Vec3.ZERO,new Vec3(0,0,1),.1f,.5f));
  assertTrue(ThermalLines.offer("one",Vec3.ZERO,new Vec3(0,0,2),.2f,.95f));
  var lines=ThermalLines.drain();assertEquals(1,lines.size());assertEquals(.95f,lines.getFirst().temperature());assertTrue(ThermalLines.drain().isEmpty());
 }
 @Test void budgetClipsButClaimsAndExistingIdCanUpdate(){
  for(int i=0;i<ThermalLines.LIMIT+100;i++)assertTrue(ThermalLines.offer(i,Vec3.ZERO,new Vec3(0,0,1),.1f,.5f));
  assertTrue(ThermalLines.offer(0,Vec3.ZERO,new Vec3(0,0,1),.1f,.9f));
  var lines=ThermalLines.drain();assertEquals(ThermalLines.LIMIT,lines.size());assertEquals(.9f,lines.getFirst().temperature());
 }
 @Test void invalidGeometryRejectedAndWidthBounded(){
  assertFalse(ThermalLines.offer(null,Vec3.ZERO,new Vec3(1,0,0),1,1));
  assertFalse(ThermalLines.offer(1,Vec3.ZERO,Vec3.ZERO,1,1));
  assertFalse(ThermalLines.offer(1,Vec3.ZERO,new Vec3(257,0,0),1,1));
  assertFalse(ThermalLines.offer(1,new Vec3(Double.NaN,0,0),Vec3.ZERO,1,1));
  assertFalse(ThermalLines.offer(1,Vec3.ZERO,new Vec3(1,0,0),Float.NaN,1));
  assertTrue(ThermalLines.offer(1,Vec3.ZERO,new Vec3(1,0,0),100,100));
  var line=ThermalLines.drain().getFirst();assertEquals(1,line.width());assertEquals(1,line.temperature());
 }
 @Test void axialViewRemainsFiniteAndWorldWidthPreserved(){
  var line=new ThermalLines.Line(Vec3.ZERO,new Vec3(0,0,2),.2f,1);
  var side=ThermalLines.side(line,new Vec3(0,0,5));assertEquals(.1,side.length(),1e-7);assertEquals(0,side.z,1e-7);
 }
}
