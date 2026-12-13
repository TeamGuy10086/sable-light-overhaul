package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sablelightoverhaul.*;
import dev.sablelightoverhaul.api.ClientMissileLaunchApi.Frame;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.*;

/** Snapshot at ignition. No Source, entity, anchor, or launcher reference survives here. */
final class MissileLaunchSmokeParticle extends TextureSheetParticle {
    private final Vec3 origin,axis,radial;
    private Vec3 wind=Vec3.ZERO;
    private final double diameter,reach,travel,life,spin,sizeBias;
    private final int epoch,seed;
    private final boolean hotLaunch;
    MissileLaunchSmokeParticle(ClientLevel level,Frame frame,Vec3 radial,RandomSource rng,SpriteSet sprites){
        super(level,frame.nozzle().x,frame.nozzle().y,frame.nozzle().z);
        hotLaunch=frame.hotProfile()!=null;
        origin=frame.smoke()==null?frame.nozzle():frame.smoke().origin();
        setPos(origin.x,origin.y,origin.z);xo=x;yo=y;zo=z;
        axis=frame.smoke()==null?frame.backwards():frame.smoke().direction();diameter=frame.smoke()==null?frame.diameter():frame.smoke().diameter();this.radial=radial;
        reach=diameter*(1+rng.nextDouble()*1.3);travel=diameter*(1+rng.nextDouble()*2);
        life=frame.smoke()==null?1.25+rng.nextDouble()*.75:frame.smoke().life()*(.85+rng.nextDouble()*.3);spin=(rng.nextDouble()-.5)*1.4;sizeBias=.8+rng.nextDouble()*.4;
        epoch=ClientFlashes.visualEpoch();seed=rng.nextInt(64);hasPhysics=false;
        roll=oRoll=rng.nextFloat()*(float)(Math.PI*2);lifetime=(int)Math.ceil(life*20);pickSprite(sprites);bounds();
    }
    private void bounds(){setBoundingBox(new AABB(x,y,z,x,y,z).inflate(diameter*(hotLaunch?2.0:1.6)));}
    @Override public AABB getRenderBoundingBox(float partial){return getBoundingBox();}
    @Override public void tick(){
        xo=x;yo=y;zo=z;oRoll=roll;
        if(++age>=lifetime||epoch!=ClientFlashes.visualEpoch()||!ClientFlashes.effectsEnabled()){remove();return;}
        double seconds=age/20.,front=hotLaunch?-Math.expm1(-seconds*8):MissileLaunchModel.travel(seconds);
        var step=ParticleWind.step();wind=wind.add(step.x(),0,step.z());
        var at=origin.add(axis.scale(travel*front)).add(radial.scale(reach*front)).add(wind).add(0,seconds*diameter*.2,0);
        setPos(at.x,at.y,at.z);roll+=spin*.05/(1+seconds*2);bounds();
    }
    @Override public ParticleRenderType getRenderType(){return MuzzleParticleLayer.ribbonReady()?MuzzleParticleLayer.TYPE:ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
    @Override public void render(VertexConsumer out,Camera camera,float partial){
        if(epoch!=ClientFlashes.visualEpoch()||!ClientFlashes.effectsEnabled())return;
        double seconds=(age+partial)/20.;alpha=(float)Math.min(1,MissileLaunchModel.opacity(seconds,life)*(hotLaunch?1.35:1));
        float size=(float)(diameter*sizeBias*(hotLaunch?.14+1.4*(-Math.expm1(-seconds*4)):MissileLaunchModel.radius(seconds)));quadSize=size;
        float rotation=oRoll+(roll-oRoll)*partial;boolean hot=seconds<(hotLaunch?.35:.16);
        if(ThermalVision.enabled() && !hot)return;
        if(!MuzzleParticleLayer.ribbonReady()){rCol=1;gCol=hot?.8f:1;bCol=hot?.5f:1;super.render(out,camera,partial);return;}
        if(SmokeResolution.capture(this))return;
        if(hot&&MuzzleParticleLayer.proceduralSmoke()){
            MuzzleSmokeMesh.drawThermalCluster(out,camera,x,y,z,xo,yo,zo,partial,size,size*.9f,rotation,
                BigSmokeModel.encodedSeed(seed,seconds/(hotLaunch?.35:.16)),alpha,alpha,0,GasVertexData.smokeLight(LightTexture.FULL_BRIGHT));
        }else if(MuzzleParticleLayer.proceduralSmoke()){
            MuzzleSmokeMesh.drawCachedPuff(out,camera,x,y,z,xo,yo,zo,partial,size,size*.9f,rotation,seed,.8f,.81f,.82f,alpha,
                GasVertexData.smokeLight(super.getLightColor(partial)));
        }else MuzzleSmokeMesh.drawAtlasPuff(out,camera,x,y,z,xo,yo,zo,partial,size,size*.9f,rotation,getU0(),getU1(),getV0(),getV1(),
            1,hot?.8f:1,hot?.5f:1,alpha,MuzzleParticleLayer.markLight(hot?LightTexture.FULL_BRIGHT:super.getLightColor(partial),hot));
    }
}
