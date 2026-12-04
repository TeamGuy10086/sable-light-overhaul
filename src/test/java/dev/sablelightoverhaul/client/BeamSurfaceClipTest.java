package dev.sablelightoverhaul.client;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BeamSurfaceClipTest {
 @Test void continuousQuadIsSplitAtTheGapAndRetainsInterpolatedColour(){
  var positions=new ArrayList<Vec3>();
  VertexConsumer sink=(VertexConsumer)Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),
   new Class<?>[]{VertexConsumer.class},(proxy,method,args)->{
    if(method.getName().equals("addVertex")&&args.length==3)
     positions.add(new Vec3(((Number)args[0]).doubleValue(),((Number)args[1]).doubleValue(),((Number)args[2]).doubleValue()));
    return method.getReturnType()==VertexConsumer.class?proxy:null;
   });
  var clip=new BeamSurfaceClip(Vec3.ZERO,new Vec3(0,0,1),new Vec3(1,0,0),new Vec3(0,1,0),1,
   List.of(new BeamSurfaceClip.Cell(-.5,0,1),new BeamSurfaceClip.Cell(.5,0,3)));
  var material=new LaserTestRenderer.Material(0,0,0);
  clip.quad(sink,material,new BeamSurfaceClip.Vertex(new Vec3(-1,-.4,0),0xff0000,255),
   new BeamSurfaceClip.Vertex(new Vec3(1,-.4,0),0xffffff,255),
   new BeamSurfaceClip.Vertex(new Vec3(1,-.4,3),0xffffff,255),
   new BeamSurfaceClip.Vertex(new Vec3(-1,-.4,3),0xff0000,255));
  assertFalse(positions.isEmpty());
  assertTrue(positions.stream().filter(p->p.x<-.01).allMatch(p->p.z<=1.00001));
  assertTrue(positions.stream().anyMatch(p->p.x>.01&&p.z>2));
  var a=new BeamSurfaceClip.Vertex(Vec3.ZERO,0xff0000,0);
  var b=new BeamSurfaceClip.Vertex(new Vec3(2,0,0),0xffffff,200);
  assertEquals(0xff8080,a.lerp(b,.5).color());
  assertEquals(100,a.lerp(b,.5).alpha());
 }
}
