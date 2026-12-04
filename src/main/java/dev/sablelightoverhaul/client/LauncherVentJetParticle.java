package dev.sablelightoverhaul.client;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sablelightoverhaul.*;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.*;
/** Very short attached gas core. The detached particles own all lingering smoke. */
final class LauncherVentJetParticle extends TextureSheetParticle {
 private final LauncherVentClient.Entry entry;
 LauncherVentJetParticle(ClientLevel level,LauncherVentClient.Entry entry){super(level,0,0,0);this.entry=entry;hasPhysics=false;pickSprite(LauncherVentClient.sprites());}
 void locate(dev.sablelightoverhaul.api.ClientLauncherVentApi.Frame frame){
  double length=LauncherVentModel.jetLength(frame,entry.power);
  float extent=(float)(length+frame.diameter()*2.6);setSize(extent,extent);
  var mid=frame.origin().add(frame.direction().scale(length*.5));setPos(mid.x,mid.y,mid.z);
  setBoundingBox(new AABB(frame.origin(),frame.origin().add(frame.direction().scale(length))).inflate(frame.diameter()*(frame.profile()!=null&&frame.profile().hotExhaust()?2.2:1.3)));
 }
 @Override public AABB getRenderBoundingBox(float partial){entry.sample(partial);return getBoundingBox();}
 @Override public void tick(){if(!entry.valid()||entry.state.finished(LauncherVentClient.now(level,0)))remove();}
 @Override public ParticleRenderType getRenderType(){return MuzzleParticleLayer.ribbonReady()?MuzzleParticleLayer.TYPE:ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
 @Override public void render(VertexConsumer out,Camera camera,float partial){
  var frame=entry.sample(partial);if(frame==null)return;
  entry.renderedTick=ProjectileStreaks.visualTick();entry.emit(partial);
  double energy=entry.state.energy(LauncherVentClient.now(level,partial));if(energy<=0||entry.power<=0)return;
  if(frame.profile()!=null&&frame.profile().hotExhaust()){
   double seconds=entry.state.age(LauncherVentClient.now(level,partial));double length=Math.min(frame.profile().reachDistance(),frame.profile().initialSpeed()*seconds);
   double width=Math.min(frame.diameter()*2,frame.diameter()*.5+length*.045);
   AaHotLaunchMesh.draw(hotFade.bind(out,energy),camera,frame.origin(),frame.direction(),length,width,seconds,entry.seed);return;
  }
  if(MuzzleParticleLayer.ribbonReady()&&SmokeResolution.capture(this,8))return;
  double time=LauncherVentClient.now(level,partial),length=LauncherVentModel.jetLength(frame,entry.power);
  int count=frame.profile()==null?8:Math.min(24,Math.max(8,(int)Math.ceil(length/(frame.diameter()*.45))));
  for(int i=0;i<count;i++){
   double t=(i+.35)/count;var at=frame.origin().add(frame.direction().scale(length*t));
   float size=(float)(frame.diameter()*(.38+.20*t)),alpha=(float)(energy*(.95-.20*t));
   float rotation=(float)(entry.seed*.37+i*2.1+time*(i%2==0?1:-1));
   if(i==0&&MuzzleParticleLayer.proceduralSmoke())MuzzleSmokeMesh.drawThermalCluster(out,camera,at.x,at.y,at.z,at.x,at.y,at.z,partial,size,size,rotation,BigSmokeModel.encodedSeed((int)(entry.seed&63),.42),alpha*.6f,alpha*.2f,0,GasVertexData.smokeLight(LightTexture.FULL_BRIGHT));
   else if(MuzzleParticleLayer.proceduralSmoke())MuzzleSmokeMesh.drawCachedPuff(out,camera,at.x,at.y,at.z,at.x,at.y,at.z,partial,size,size,rotation,(int)((entry.seed+i*13)&63),.86f,.87f,.88f,alpha,GasVertexData.smokeLight(getLightColor(partial)));
   else MuzzleSmokeMesh.drawAtlasPuff(out,camera,at.x,at.y,at.z,at.x,at.y,at.z,partial,size,size,rotation,getU0(),getU1(),getV0(),getV1(),.86f,.87f,.88f,alpha,
       MuzzleParticleLayer.ribbonReady()?MuzzleParticleLayer.markLight(getLightColor(partial),false):getLightColor(partial));
  }
 }
 private final MissileLaunchAlpha hotFade=new MissileLaunchAlpha();
}


