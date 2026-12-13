package dev.sablelightoverhaul.meteor;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.Random;
class MeteorNightTest {
 @Test void nightBoundary(){
  assertFalse(MeteorNight.eligible(12999,-1,4));
  assertTrue(MeteorNight.eligible(13000,-1,4));
  assertFalse(MeteorNight.eligible(13000,-1,0));
  assertTrue(MeteorNight.eligible(22999,-1,1));
  assertFalse(MeteorNight.eligible(23000,-1,1));
  assertFalse(MeteorNight.eligible(18000,0,1));
  assertTrue(MeteorNight.eligible(42000,0,1));
 }
 @Test void oneDrawOnMiss(){
  int[] n={0};assertNull(MeteorNight.select(999,5,100,()->{n[0]++;return .05;}));assertEquals(1,n[0]);
  assertNull(MeteorNight.select(1,0,100,()->0));
  assertNull(MeteorNight.select(0,100,100,()->fail()));
 }
 @Test void separateComet(){
  var r=new Random(42);int total=0,big=0;
  for(int i=0;i<100000;i++){
   var roll=MeteorNight.select(9,5,25,r::nextDouble);
   if(roll!=null){total++;if(roll.comet())big++;}
  }
  assertEquals(5000,total,250);assertEquals(.25,big/(double)total,.025);
 }
 @Test void multiplayer(){
  int[] counts=new int[8];var r=new Random(204);
  for(int i=0;i<80000;i++){
   var selected=MeteorNight.select(8,100,100,r::nextDouble);
   assertTrue(selected.comet());counts[selected.player()]++;
  }
  for(int n:counts)assertEquals(10000,n,400);
  assertFalse(MeteorNight.select(1,100,0,()->0).comet());
 }
}
