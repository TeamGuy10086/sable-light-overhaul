package dev.sablelightoverhaul;
import dev.sablelightoverhaul.api.ClientLauncherVentApi;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LauncherVentModelTest {
 @Test void exitPulseStartsImmediatelyAndStopsAtRequestedDurationRatherThanIgnition(){
  for(double duration:new double[]{.20,.314,.353}){
   var state=new LauncherVentModel.State(100,duration);
   assertTrue(state.claimEmission(100,2000));assertFalse(state.claimEmission(100.03,2000));
   assertTrue(state.claimEmission(100.05,2001));assertFalse(state.claimEmission(100+duration,2009));
   assertTrue(state.energy(100+duration+.05)>0);assertTrue(state.finished(100+duration+.101));
  }
 }
 @Test void repeatedStopCannotRestartOrExtendTheJetAndRenderReplayCannotDoubleEmit(){
  var state=new LauncherVentModel.State(2,.4);state.stop(2.1);state.stop(2.3);
  assertFalse(state.emitting(2.2));assertEquals(0,state.energy(2.3));
  assertFalse(state.claimEmission(2.3,100));assertTrue(state.finished(2.201));
 }
 @Test void detachedSmokeDeceleratesExpandsAndFadesWithoutASourceReference(){
  double prior=0,step=Double.POSITIVE_INFINITY;
  for(int i=1;i<100;i++){
   double age=i*.05,next=LauncherVentModel.travel(age);assertTrue(next>prior);assertTrue(next-prior<step);
   step=next-prior;prior=next;assertTrue(next<1/3.2);
  }
  assertTrue(LauncherVentModel.radius(2)>LauncherVentModel.radius(.1));
  assertEquals(0,LauncherVentModel.opacity(4,4));assertTrue(LauncherVentModel.opacity(0,4)>0);
 }
 @Test void ventDimensionsComeFromTheOpeningAndNormalizeDirection(){
  var frame=new ClientLauncherVentApi.Frame(new Vec3(20,30,40),new Vec3(0,-8,0),1.1808,1.25,true);
  assertEquals(new Vec3(0,-1,0),frame.direction());assertEquals(1.1808,frame.diameter());
  assertEquals(6,LauncherVentModel.smokePerTick(1.25));assertTrue(LauncherVentModel.jetLength(.426,1)<LauncherVentModel.jetLength(1.1808,1.25));
  assertThrows(IllegalArgumentException.class,()->new ClientLauncherVentApi.Frame(Vec3.ZERO,Vec3.ZERO,.6,1,true));
 }
}
