package dev.sablelightoverhaul.client;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sablelightoverhaul.GasVertexData;
import dev.sablelightoverhaul.WeaponMuzzleModel;
import dev.sablelightoverhaul.api.ClientWeaponMuzzleApi.Pose;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.*;

/** Released, low-opacity cold gas. No emitter, entity, collision or heat/light source. */
final class WeaponMuzzleSmoke extends TextureSheetParticle {
    private final Vec3 origin,velocity;
    private final double diameter,life,sizeBias,spin,opacity,born;
    private final int seed,epoch=ClientFlashes.visualEpoch();
    private Vec3 wind=Vec3.ZERO;
    WeaponMuzzleSmoke(ClientLevel level,Pose pose,double diameter,RandomSource rng,SpriteSet sprites){
        super(level,pose.muzzle().x,pose.muzzle().y,pose.muzzle().z);this.diameter=diameter;born=WeaponMuzzleClient.now(net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        double angle=Math.PI*.25+rng.nextInt(4)*Math.PI*.5+(rng.nextDouble()-.5)*.35;
        var radial=pose.side().scale(Math.cos(angle)).add(pose.up().scale(Math.sin(angle)));
        origin=pose.muzzle().add(pose.axis().scale(diameter*.6)).add(radial.scale(diameter*(.5+rng.nextDouble())));
        velocity=pose.axis().scale(diameter*5*(.5+rng.nextDouble())).add(radial.scale(diameter*3*(.5+rng.nextDouble())));
        life=.85+.6*rng.nextDouble();sizeBias=.85+.3*rng.nextDouble();opacity=.10+.06*rng.nextDouble();spin=(rng.nextDouble()-.5)*1.3;seed=rng.nextInt(64);
        lifetime=(int)Math.ceil(life*20);hasPhysics=false;pickSprite(sprites);setPos(origin.x,origin.y,origin.z);xo=x;yo=y;zo=z;roll=oRoll=rng.nextFloat()*6.283185f;bounds();
    }
    private void bounds(){float width=(float)Math.max(1,diameter*14);setSize(width,width);setBoundingBox(new AABB(x,y,z,x,y,z).inflate(width*.5));}
    @Override public AABB getRenderBoundingBox(float partial){return getBoundingBox();}
    @Override public void tick(){
        xo=x;yo=y;zo=z;oRoll=roll;
        age++;
        if(WeaponMuzzleClient.now(0)-born>=life||epoch!=ClientFlashes.visualEpoch()||!ClientFlashes.effectsEnabled()){remove();return;}
        double ageSeconds=Math.max(0,WeaponMuzzleClient.now(0)-born);var step=ParticleWind.step();wind=wind.add(step.x(),0,step.z());
        var p=origin.add(velocity.scale(WeaponMuzzleModel.smokeTravel(ageSeconds))).add(wind).add(0,.12*ageSeconds,0);setPos(p.x,p.y,p.z);roll+=spin*.05;bounds();
    }
    @Override public ParticleRenderType getRenderType(){return MuzzleParticleLayer.ribbonReady()?MuzzleParticleLayer.TYPE:ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
    @Override public void render(VertexConsumer out,Camera camera,float partial){
        if (ThermalVision.enabled()) return;
        if(epoch!=ClientFlashes.visualEpoch()||!ClientFlashes.effectsEnabled())return;
        double seconds=Math.max(0,WeaponMuzzleClient.now(partial)-born),t=Math.clamp(seconds/life,0,1);
        alpha=(float)(opacity*Math.min(1,seconds/.04)*Math.pow(1-t,1.4));
        quadSize=(float)(Math.max(.10,diameter*.55)*sizeBias*(1+3*t));rCol=.73f;gCol=.74f;bCol=.76f;
        if(!MuzzleParticleLayer.ribbonReady()){super.render(out,camera,partial);return;}
        if(SmokeResolution.capture(this))return;
        float rotation=oRoll+(roll-oRoll)*partial;
        if(MuzzleParticleLayer.proceduralSmoke())MuzzleSmokeMesh.drawCachedPuff(out,camera,x,y,z,xo,yo,zo,partial,quadSize,quadSize,rotation,seed,rCol,gCol,bCol,alpha,GasVertexData.smokeLight(getLightColor(partial)));
        else MuzzleSmokeMesh.drawAtlasPuff(out,camera,x,y,z,xo,yo,zo,partial,quadSize,quadSize,rotation,getU0(),getU1(),getV0(),getV1(),rCol,gCol,bCol,alpha,MuzzleParticleLayer.markLight(getLightColor(partial),false));
    }
}
