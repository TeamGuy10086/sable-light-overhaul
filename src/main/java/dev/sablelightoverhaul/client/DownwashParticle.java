package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sablelightoverhaul.DownwashModel;
import dev.sablelightoverhaul.GasVertexData;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.world.phys.*;

/** Cached ground path plus rolling motion, rendered by the existing sorted cold-smoke pass. */
final class DownwashParticle extends TextureSheetParticle {
    private final Vec3[] path;
    private final DownwashModel.Profile profile;
    private final double size;
    private final boolean followGround;
    private final int seed,epoch;
    private final DownwashProjection projection=new DownwashProjection();
    private Vec3 wind=Vec3.ZERO;
    DownwashParticle(ClientLevel level,Vec3[] path,DownwashModel.Profile profile,double seconds,double size,int color,int seed,SpriteSet sprites){this(level,path,profile,seconds,size,color,seed,sprites,true);}
    DownwashParticle(ClientLevel level,Vec3[] path,DownwashModel.Profile profile,double seconds,double size,int color,int seed,SpriteSet sprites,boolean followGround){
        super(level,path[0].x,path[0].y,path[0].z);this.path=path;this.profile=profile;this.size=size;this.seed=seed;this.followGround=followGround;
        epoch=ClientFlashes.visualEpoch();hasPhysics=false;lifetime=(int)(seconds*20);pickSprite(sprites);
        rCol=((color>>16)&255)/255f;gCol=((color>>8)&255)/255f;bCol=(color&255)/255f;
        roll=oRoll=(float)((seed%1024)*.618%2*Math.PI);bounds();
    }
    @Override public void tick(){
        xo=x;yo=y;zo=z;oRoll=roll;
        if(++age>=lifetime||epoch!=ClientFlashes.visualEpoch()||!ClientFlashes.effectsEnabled()){remove();return;}
        double t=age/(double)lifetime;
        double along=Math.min(1,DownwashModel.travel(t))*4;
        int index=Math.min(3,(int)along);Vec3 at=path[index].lerp(path[index+1],along-index);
        var windStep=ParticleWind.step();wind=wind.add(windStep.x()*t,0,windStep.z()*t);
        double lift=profile.lift()*t*t;
        double rolling=Math.sin(t*Math.PI*2+seed)*.14*Math.sin(t*Math.PI);
        setPos(at.x+wind.x,at.y+(followGround?lift+Math.max(0,rolling):0),at.z+wind.z);
        roll+=.025f*(1-.7f*(float)t)*(seed%2==0?1:-1);bounds();
    }
    private void bounds(){setBoundingBox(new AABB(x,y,z,x,y,z).inflate(size*2.5));}
    @Override public AABB getRenderBoundingBox(float partial){return getBoundingBox().inflate(.3);}
    @Override public ParticleRenderType getRenderType(){return MuzzleParticleLayer.ribbonReady()?MuzzleParticleLayer.TYPE:ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
    @Override public void render(VertexConsumer out,Camera camera,float partial){
        if(ThermalVision.enabled())return;
        if(epoch!=ClientFlashes.visualEpoch()||!ClientFlashes.effectsEnabled())return;
        double t=(age+partial)/(double)lifetime;
        alpha=(float)(DownwashModel.opacity(t)*Math.min(.95,.55+.3*profile.strength()));
        quadSize=(float)(size*(1+t*1.5));
        if(!MuzzleParticleLayer.ribbonReady()){super.render(out,camera,partial);return;}
        if(SmokeResolution.capture(this,8))return;
        float w=quadSize;
        var eye=camera.getPosition();double dx=eye.x-x,dy=eye.y-y,dz=eye.z-z;
        double vertical=dy*dy/Math.max(1e-8,dx*dx+dy*dy+dz*dz);
        float aspect=(float)DownwashModel.projectedAspect(t,vertical);
        var center=new Vec3(net.minecraft.util.Mth.lerp(partial,xo,x)-eye.x,
            net.minecraft.util.Mth.lerp(partial,yo,y)-eye.y,net.minecraft.util.Mth.lerp(partial,zo,z)-eye.z);
        var up=new org.joml.Vector3f(0,1,0).rotate(camera.rotation());
        out=projection.bind(out,center,new Vec3(up),aspect);
        float rotation=oRoll+(roll-oRoll)*partial;
        if(MuzzleParticleLayer.proceduralSmoke())
            MuzzleSmokeMesh.drawCachedPuff(out,camera,x,y,z,xo,yo,zo,partial,w,w,rotation,seed,rCol,gCol,bCol,alpha,GasVertexData.smokeLight(getLightColor(partial)));
        else MuzzleSmokeMesh.drawAtlasPuff(out,camera,x,y,z,xo,yo,zo,partial,w,w,rotation,getU0(),getU1(),getV0(),getV1(),
            rCol,gCol,bCol,alpha,MuzzleParticleLayer.markLight(getLightColor(partial),false));
    }
}
