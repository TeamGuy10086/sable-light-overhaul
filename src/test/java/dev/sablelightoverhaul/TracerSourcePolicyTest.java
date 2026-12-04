package dev.sablelightoverhaul;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TracerSourcePolicyTest {
 @Test void aaBirthStyleAndAirLegacyCapAreIndependent(){
  var p=new TracerSourcePolicy();Object w=new Object();var aa=UUID.randomUUID();var air=UUID.randomUUID();
  p.declare(w,aa,128,.92);p.declare(w,air,2.5);
  assertEquals(.92,p.findStyle(w,aa).minimumTravel());assertEquals(0,p.findStyle(w,air).minimumTravel());
  var locked=p.findStyle(w,aa);p.clear(w,aa);p.declare(w,aa,20,8);assertEquals(.92,locked.minimumTravel());
  p.bind(new Object());assertNull(p.findStyle(w,aa));
  assertThrows(IllegalArgumentException.class,()->p.declare(w,aa,128,Double.NaN));
 }
 @Test void explicitSourceSeparatesAirFromAaAndWorlds(){
  var policy=new TracerSourcePolicy();Object world=new Object();var air=UUID.randomUUID();var aa=UUID.randomUUID();
  policy.declare(world,air,4);assertEquals(4,policy.find(world,air));assertTrue(Double.isNaN(policy.find(world,aa)));
  Object next=new Object();assertTrue(Double.isNaN(policy.find(next,air)));policy.bind(next);assertTrue(Double.isNaN(policy.find(world,air)));
  policy.bind(world);assertTrue(Double.isNaN(policy.find(world,air)));
 }
 @Test void inFlightCapSurvivesClearAndChangedFutureDeclaration(){
  var policy=new TracerSourcePolicy();Object world=new Object();var air=UUID.randomUUID();policy.declare(world,air,4);
  double locked=TracerSourcePolicy.lock(Double.NaN,policy.find(world,air));policy.clear(world,air);
  locked=TracerSourcePolicy.lock(locked,policy.find(world,air));assertEquals(4,locked);
  policy.declare(world,air,8);assertEquals(4,TracerSourcePolicy.lock(locked,policy.find(world,air)));assertEquals(8,TracerSourcePolicy.lock(Double.NaN,policy.find(world,air)));
 }
 @Test void capAppliesAfterNormalSlowFrameAndTerminalBudgetsWithoutEnlargingLegacy(){
  assertEquals(4,TracerSourcePolicy.budget(18,4));assertEquals(4,TracerSourcePolicy.budget(30,4));
  assertEquals(1.5,TracerSourcePolicy.budget(1.5,4));assertEquals(18,TracerSourcePolicy.budget(18,Double.NaN));assertEquals(18,TracerSourcePolicy.budget(18,128));
 }
 @Test void invalidInputsAndSourceCapacityAreBounded(){
  var p=new TracerSourcePolicy();Object world=new Object();var first=UUID.randomUUID();p.declare(world,first,4);
  for(int i=0;i<TracerSourcePolicy.MAX_SOURCES;i++)p.declare(world,UUID.randomUUID(),4);
  assertTrue(Double.isNaN(p.find(world,first)));
  for(double length:new double[]{0,-1,Double.NaN,Double.POSITIVE_INFINITY,129})assertThrows(IllegalArgumentException.class,()->p.declare(world,first,length));
 }
}
