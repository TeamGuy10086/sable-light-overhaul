package dev.sablelightoverhaul.client;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sablelightoverhaul.GasVertexData;
import net.minecraft.client.Camera;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Proxy;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class ColdSmokeEvolutionTest {
 @Test void materialTimeIsFiniteBoundedMonotonicAndDecelerates(){
  for(int seed=0;seed<64;seed++){
   assertEquals(0,ColdSmokeEvolution.frameUnits(0,seed));int prior=0;
   for(int i=0;i<200;i++){int n=ColdSmokeEvolution.frameUnits(i/20.,seed);assertTrue(n>=prior&&n<=480);prior=n;}
  }
  assertEquals(0,ColdSmokeEvolution.frameUnits(Double.NaN,0));assertFalse(ColdSmokeEvolution.enabled(),"opt in only, never change 763 by default");
  assertTrue(ColdSmokeEvolution.frameUnits(1,0)>ColdSmokeEvolution.frameUnits(5,0)-ColdSmokeEvolution.frameUnits(4,0));
 }
 @Test void oneQuadKeepsColdSeedAndRecoversTimeLocalPositionAndThickFlag(){
  for(int seed:new int[]{0,17,63})for(double seconds:new double[]{0,.5,2,8})for(boolean thick:new boolean[]{false,true}){
   List<float[]> uv=new ArrayList<>();List<float[]> color=new ArrayList<>();
   VertexConsumer out=(VertexConsumer)Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),new Class<?>[]{VertexConsumer.class},(p,m,a)->{
    if(m.getName().equals("setUv"))uv.add(new float[]{(float)a[0],(float)a[1]});
    if(m.getName().equals("setColor"))color.add(new float[]{(float)a[0],(float)a[3]});return p;
   });
   MuzzleSmokeMesh.drawEvolvingColdPuff(out,new Camera(),0,0,0,0,0,0,0,2,3,.2f,seed,seconds,.25f,.26f,.27f,.7f,GasVertexData.smokeLight(0xF000F0),thick);
   assertEquals(4,uv.size());assertEquals(4,color.size());
   for(float[] v:uv){int decoded=(int)Math.floor((v[0]+1.5)/4);assertEquals(-64-seed,decoded);assertTrue(Math.abs(decoded)<128,"never thermal");
    int q=(int)Math.floor((v[1]-7)/4);assertEquals(ColdSmokeEvolution.frameUnits(seconds,seed),q);
    float y=v[1]-8-q*4;assertEquals(thick,y>1.1);if(thick)y-=2;assertEquals(.8,Math.abs(y),.0002);
   }
   for(float[] c:color){assertEquals(.25f,c[0]);assertEquals(.7f,c[1]);}
  }
 }
}
