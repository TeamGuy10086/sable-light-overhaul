package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sablelightoverhaul.BigSmokeModel;
import dev.sablelightoverhaul.GasVertexData;
import dev.sablelightoverhaul.SmoothboreMuzzleModel;
import dev.sablelightoverhaul.api.ClientSmoothboreMuzzleApi.*;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.*;

/** Initial core may bind briefly; released gas has no emitter reference and never inherits its motion. */
final class SmoothboreMuzzleParticle extends TextureSheetParticle {
    private Source source;
    private final boolean core;
    private final Vec3 origin,axis,radial;
    private final double diameter,life,reach,forward,sizeBias,spin;
    private final SmoothboreMuzzleConfig.Settings settings;
    private final int epoch,seed;
    private Vec3 wind=Vec3.ZERO;
    SmoothboreMuzzleParticle(ClientLevel level,Pose pose,Source source,boolean core,Vec3 radial,double diameter,
                            SmoothboreMuzzleConfig.Settings settings,RandomSource rng,SpriteSet sprites){
        super(level,pose.muzzle().x,pose.muzzle().y,pose.muzzle().z);
        this.core=core;this.source=core?source:null;this.origin=pose.muzzle();this.axis=pose.axis();this.radial=radial;
        this.diameter=diameter;this.settings=settings;epoch=ClientFlashes.visualEpoch();seed=rng.nextInt(64);
        life=core?settings.hot():settings.life()*(.8+rng.nextDouble()*.4);
        reach=diameter*settings.spread()*(.5+rng.nextDouble()*.5);
        forward=diameter*settings.travel()*(.35+rng.nextDouble()*.65);
        sizeBias=.8+rng.nextDouble()*.4;spin=settings.spin()*(rng.nextBoolean()?1:-1);
        roll=oRoll=rng.nextFloat()*(float)(Math.PI*2);lifetime=(int)Math.ceil(life*20);hasPhysics=false;pickSprite(sprites);
        var at=origin.add(axis.scale(diameter*(core?.4:.25)));
        setPos(at.x,at.y,at.z);xo=x;yo=y;zo=z;bounds();
    }
    private void bounds(){setBoundingBox(new AABB(x,y,z,x,y,z).inflate(diameter*3));}
    @Override public AABB getRenderBoundingBox(float partial){return getBoundingBox();}
    @Override public void tick(){
        xo=x;yo=y;zo=z;oRoll=roll;
        if(++age>=lifetime||epoch!=ClientFlashes.visualEpoch()||!ClientFlashes.effectsEnabled()||!SmoothboreMuzzleConfig.ENABLED.get()){remove();source=null;return;}
        double t=age/20.;
        if(core){if(t>=.1)source=null;}
        else {
            var step=ParticleWind.step();wind=wind.add(step.x(),0,step.z());
            double travel=SmoothboreMuzzleModel.travel(t);
            var at=origin.add(axis.scale(diameter*.25+forward*travel)).add(radial.scale(reach*travel))
                .add(wind).add(0,diameter*.16*t,0);
            setPos(at.x,at.y,at.z);
        }
        roll+=spin*.05f/(1+t*2);bounds();
    }
    @Override public ParticleRenderType getRenderType(){return MuzzleParticleLayer.ribbonReady()?MuzzleParticleLayer.TYPE:ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
    @Override public void render(VertexConsumer out,Camera camera,float partial){
        if(epoch!=ClientFlashes.visualEpoch()||!ClientFlashes.effectsEnabled()||!SmoothboreMuzzleConfig.ENABLED.get())return;
        double seconds=(age+partial)/20.;
        if(core&&source!=null&&seconds<.1){
            var pose=source.sample(level,partial);
            if(pose==null)source=null;
            else {var at=pose.muzzle().add(pose.axis().scale(diameter*.4));setPos(at.x,at.y,at.z);xo=x;yo=y;zo=z;bounds();}
        }
        float opacity=(float)(core?.94*Math.pow(Math.max(0,1-seconds/life),.5):settings.opacity()*SmoothboreMuzzleModel.alpha(seconds,life,false));
        float size=(float)(diameter*(core?.68:.25*sizeBias*SmoothboreMuzzleModel.growth(seconds)));
        alpha=opacity;quadSize=size;float rotation=oRoll+(roll-oRoll)*partial;
        boolean hot=seconds<settings.hot();
        if(ThermalVision.enabled() && !hot)return;
        if(!MuzzleParticleLayer.ribbonReady()){
            rCol=hot?1:.78f;gCol=hot?.78f:.79f;bCol=hot?.4f:.8f;
            super.render(out,camera,partial);return;
        }
        if(SmokeResolution.capture(this))return;
        if(hot&&MuzzleParticleLayer.proceduralSmoke()){
            int material=BigSmokeModel.encodedSeed(seed,seconds/settings.hot());
            MuzzleSmokeMesh.drawThermalCluster(out,camera,x,y,z,xo,yo,zo,partial,size,size*.8f,rotation,material,opacity,opacity,0,GasVertexData.smokeLight(LightTexture.FULL_BRIGHT));
        }else if(MuzzleParticleLayer.proceduralSmoke()){
            MuzzleSmokeMesh.drawCachedPuff(out,camera,x,y,z,xo,yo,zo,partial,size,size*.9f,rotation,seed,.78f,.79f,.8f,opacity,
                GasVertexData.smokeLight(super.getLightColor(partial)));
        }else MuzzleSmokeMesh.drawAtlasPuff(out,camera,x,y,z,xo,yo,zo,partial,size,size*.9f,rotation,getU0(),getU1(),getV0(),getV1(),
            hot?1:.78f,hot?.78f:.79f,hot?.4f:.8f,opacity,MuzzleParticleLayer.markLight(hot?LightTexture.FULL_BRIGHT:super.getLightColor(partial),hot));
    }
}
