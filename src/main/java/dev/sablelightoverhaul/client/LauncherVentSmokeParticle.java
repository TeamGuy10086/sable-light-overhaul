package dev.sablelightoverhaul.client;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sablelightoverhaul.*;
import dev.sablelightoverhaul.api.ClientLauncherVentApi.Frame;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.*;
/** Detached world snapshot. No Source/launcher/shot reference and no collision work. */
final class LauncherVentSmokeParticle extends TextureSheetParticle {
 private final Vec3 origin,velocity;
 private final dev.sablelightoverhaul.api.ClientLauncherVentApi.JetProfile profile;
 private final Vec3 axis,groundPoint,hotSpread;
 private final double axialSpeed;
 private final double diameter,life,spin,sizeBias;
 private final int epoch,seed;
 private Vec3 wind=Vec3.ZERO;
 LauncherVentSmokeParticle(ClientLevel level,Frame frame,RandomSource rng,SpriteSet sprites){
  super(level,frame.origin().x,frame.origin().y,frame.origin().z);
  diameter=frame.diameter();axis=frame.direction();profile=frame.profile();groundPoint=profile==null?null:frame.origin().add(axis.scale(profile.reachDistance()));
  var side=axis.cross(Math.abs(axis.y)>.9?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();var up=axis.cross(side);
  double angle=rng.nextDouble()*Math.PI*2;var radial=side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
  hotSpread=profile!=null&&profile.hotExhaust()&&profile.groundNormal()!=null?AaHotLaunchModel.groundSpread(axis,radial,profile.groundNormal()):Vec3.ZERO;
  origin=frame.origin().add(axis.scale(diameter*.05)).add(radial.scale(diameter*.18*Math.sqrt(rng.nextDouble())));
  velocity=axis.scale((profile==null?diameter*(10+4*frame.power()):profile.initialSpeed())*(.85+.3*rng.nextDouble())).add(radial.scale(diameter*(1+frame.power())*rng.nextDouble()));
  axialSpeed=velocity.dot(axis);
  double jitter=rng.nextDouble();life=profile==null?(2.5+jitter*1.1)*Math.sqrt(Math.max(.45,diameter)):profile.lifeSeconds()*(.95+.1*jitter);spin=(rng.nextDouble()-.5)*1.7;sizeBias=.85+.3*rng.nextDouble();
  epoch=ClientFlashes.visualEpoch();seed=rng.nextInt(64);hasPhysics=false;lifetime=(int)Math.ceil(life*20);roll=oRoll=rng.nextFloat()*(float)(Math.PI*2);
  setPos(origin.x,origin.y,origin.z);xo=x;yo=y;zo=z;pickSprite(sprites);bounds();
 }
 private double smokeScale(){return profile==null?1:profile.smokeScale();}
 private void bounds(){float width=(float)(diameter*4.6*smokeScale());setSize(width,width);setBoundingBox(new AABB(x,y,z,x,y,z).inflate(diameter*2.3*smokeScale()));}
 @Override public AABB getRenderBoundingBox(float partial){return getBoundingBox();}
 @Override public void tick(){
  xo=x;yo=y;zo=z;oRoll=roll;
  if(++age>=lifetime||epoch!=ClientFlashes.visualEpoch()||!ClientFlashes.effectsEnabled()){remove();return;}
  double seconds=age/20.;var step=ParticleWind.step();wind=wind.add(step.x(),0,step.z());
  var at=profile==null?origin.add(velocity.scale(LauncherVentModel.travel(seconds))):origin.add(axis.scale(LauncherVentModel.profileTravel(seconds,axialSpeed,profile.reachDistance()))).add(velocity.subtract(axis.scale(axialSpeed)).scale(LauncherVentModel.travel(seconds)));
  if(profile!=null&&profile.hotExhaust()&&profile.groundNormal()!=null){double after=seconds-AaHotLaunchModel.arrival(axialSpeed,profile.reachDistance());if(after>0){double slide=Math.min(12,axialSpeed*.18)*(-Math.expm1(-2*after))/2;at=origin.add(axis.scale(profile.reachDistance())).add(hotSpread.scale(slide));}}
  at=at.add(wind).add(0,.13*seconds*seconds,0);
  if(profile!=null)at=LauncherVentModel.aboveSurface(at,groundPoint,profile.groundNormal());
  setPos(at.x,at.y,at.z);roll+=spin*.05/(1+seconds*2);bounds();
 }
 @Override public ParticleRenderType getRenderType(){return MuzzleParticleLayer.ribbonReady()?MuzzleParticleLayer.TYPE:ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
 @Override public void render(VertexConsumer out,Camera camera,float partial){
  if(epoch!=ClientFlashes.visualEpoch()||!ClientFlashes.effectsEnabled())return;
  double seconds=(age+partial)/20.;alpha=(float)LauncherVentModel.opacity(seconds,life);
  float size=(float)(diameter*smokeScale()*sizeBias*LauncherVentModel.radius(seconds));quadSize=size;
        if(ThermalVision.enabled() && (age+partial)/20. >= (profile!=null&&profile.hotExhaust()?AaHotLaunchModel.arrival(axialSpeed,profile.reachDistance())+.18:.10))return;
  if(!MuzzleParticleLayer.ribbonReady()){rCol=.82f;gCol=.83f;bCol=.84f;super.render(out,camera,partial);return;}
  if(SmokeResolution.capture(this,profile!=null&&profile.groundNormal()!=null?8:16))return;
  float rotation=oRoll+(roll-oRoll)*partial;
  double heatTime=profile!=null&&profile.hotExhaust()?AaHotLaunchModel.arrival(axialSpeed,profile.reachDistance())+.18:.10;
  if(seconds<heatTime&&MuzzleParticleLayer.proceduralSmoke())MuzzleSmokeMesh.drawThermalCluster(out,camera,x,y,z,xo,yo,zo,partial,size,size,rotation,BigSmokeModel.encodedSeed(seed,seconds/heatTime),alpha,alpha*.65f,0,GasVertexData.smokeLight(LightTexture.FULL_BRIGHT));
  else if(MuzzleParticleLayer.proceduralSmoke())MuzzleSmokeMesh.drawCachedPuff(out,camera,x,y,z,xo,yo,zo,partial,size,size,rotation,seed,.82f,.83f,.84f,alpha,GasVertexData.smokeLight(super.getLightColor(partial)));
  else MuzzleSmokeMesh.drawAtlasPuff(out,camera,x,y,z,xo,yo,zo,partial,size,size,rotation,getU0(),getU1(),getV0(),getV1(),.82f,.83f,.84f,alpha,MuzzleParticleLayer.markLight(super.getLightColor(partial),false));
 }
}
