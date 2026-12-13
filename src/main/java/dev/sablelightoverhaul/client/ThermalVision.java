package dev.sablelightoverhaul.client;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.*;
import org.joml.Matrix4f;
import static org.lwjgl.opengl.GL33.*;

/** Temperature on existing world draws. No scene/heat target, readback, copy or fullscreen draw. */
public final class ThermalVision {
 private static boolean active;private static Object world;
 static int lastVertices,lastEntityCount;static boolean lastTruncated;
 static java.util.Map<String,Integer> lastVertexKinds=java.util.Map.of();
 private ThermalVision(){}
 public static boolean enabled(){return active;}
 public static void setEnabled(boolean value){
  RenderSystem.assertOnRenderThread();
  if(value&&IrisCompat.shaderPackInUse()&&!IrisCompat.thermalDirectPack()){
   var player=Minecraft.getInstance().player;if(player!=null)player.displayClientMessage(Component.translatable("sablelightoverhaul.thermal.unsupported"),true);value=false;
  }
  ThermalLines.clear();active=value&&Minecraft.getInstance().level!=null;if(!active)ThermalDirect.disable();
 }
 public static void toggleWithMessage(){setEnabled(!active);var p=Minecraft.getInstance().player;if(p!=null)p.displayClientMessage(Component.translatable(active?"sablelightoverhaul.thermal.on":"sablelightoverhaul.thermal.off"),true);}
 /** Retained callback for binary compatibility; there is no thermal fullscreen shader to register. */
 public static void registerShaders(RegisterShadersEvent event){ThermalDirect.clear();}
 public static void tick(ClientTickEvent.Post event){
  var m=Minecraft.getInstance();if(world!=m.level){active=false;ThermalDirect.disable();ThermalLines.clear();world=m.level;}
  if(active&&m.getOverlay()==null&&IrisCompat.shaderPackInUse()&&!IrisCompat.thermalDirectPack())setEnabled(false);
 }
 /** Legacy caller compatibility. Intentionally no presentation pass. */
 public static void presentWorld(){}
 /** Old bootstrap listener remains binary compatible; drawing is now ordered after API producers. */
 public static void renderHeat(RenderLevelStageEvent event){}
 public static void renderWorldLines(RenderLevelStageEvent event){
  if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
  if(!active){ThermalLines.clear();return;}
  var lines=ThermalLines.drain();lastVertices=0;lastEntityCount=0;lastTruncated=false;lastVertexKinds=java.util.Map.of();
  if(lines.isEmpty())return;
  var m=Minecraft.getInstance();var eye=event.getCamera().getPosition();
  var oldProjection=new Matrix4f(RenderSystem.getProjectionMatrix());var sorting=RenderSystem.getVertexSorting();
  var stack=RenderSystem.getModelViewStack();stack.pushMatrix();
  try(NativeRenderState state=NativeRenderState.capture()){
   stack.set(event.getModelViewMatrix());RenderSystem.applyModelViewMatrix();
   RenderSystem.setProjectionMatrix(event.getProjectionMatrix(),sorting);
   if(IrisCompat.shaderPackInUse())RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getParticleShader);
   var out=MuzzleParticleLayer.TYPE.begin(Tesselator.getInstance(),m.getTextureManager());
   RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL_LEQUAL);RenderSystem.depthMask(false);RenderSystem.disableCull();
   for(var line:lines){
    var side=ThermalLines.side(line,eye);var a=line.start().subtract(eye);var b=line.end().subtract(eye);
    int t=Math.clamp(Math.round(line.temperature()*255),0,255);
    for(var p:new net.minecraft.world.phys.Vec3[]{a.subtract(side),b.subtract(side),b.add(side),a.add(side)})
     out.addVertex((float)p.x,(float)p.y,(float)p.z).setUv(0,0).setColor(t,t,t,255).setUv2(248,251);
    lastVertices+=4;
   }
   var mesh=out.build();if(mesh!=null)BufferUploader.drawWithShader(mesh);
  }finally{stack.popMatrix();RenderSystem.applyModelViewMatrix();RenderSystem.setProjectionMatrix(oldProjection,sorting);}
 }
}
