package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sablelightoverhaul.MissileLaunchModel;
import dev.sablelightoverhaul.api.ClientMissileEffectsApi;
import dev.sablelightoverhaul.api.ClientMissileLaunchApi.Frame;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.world.phys.AABB;

/** One ordinary flame-layer carrier; never enters the reduced-resolution smoke queue. */
final class MissileLaunchFlameParticle extends Particle {
    private final MissileLaunchClient.Entry entry;
    private final MissileLaunchAlpha fade=new MissileLaunchAlpha();
    MissileLaunchFlameParticle(ClientLevel level,MissileLaunchClient.Entry entry){super(level,0,0,0);this.entry=entry;hasPhysics=false;lifetime=Integer.MAX_VALUE;}
    void locate(Frame f){var at=f.nozzle();setPos(at.x,at.y,at.z);xo=x;yo=y;zo=z;}
    @Override public void tick(){/* Independent controller samples even when offscreen. */}
    @Override public ParticleRenderType getRenderType(){return ClientMissileEffectsApi.flameLayer();}
    @Override public AABB getRenderBoundingBox(float partial){
        var f=entry.sample(partial);if(f==null)return getBoundingBox();
        double length=f.hotProfile()==null?MissileLaunchModel.flameLength(f.diameter(),2):dev.sablelightoverhaul.AaHotLaunchModel.length(f.hotProfile());
        double width=f.hotProfile()==null?MissileLaunchModel.flameWidth(f.diameter(),2):dev.sablelightoverhaul.AaHotLaunchModel.width(f.diameter(),length);
        return new AABB(f.nozzle(),f.nozzle().add(f.backwards().scale(length))).inflate(width*2);
    }
    @Override public void render(VertexConsumer out,Camera camera,float partial){
        if(!entry.valid())return;
        var f=entry.sample(partial);double power=entry.energy(partial);
        if(f==null||power<=.002)return;
        // Freeze shape at the last output power during shutdown; opacity, not merely geometry, fades.
        double shapePower=entry.shapePower;
        if(f.hotProfile()!=null){double length=dev.sablelightoverhaul.AaHotLaunchModel.length(f.hotProfile());AaHotLaunchMesh.draw(fade.bind(out,Math.min(1,power)),camera,f.nozzle(),f.backwards(),length,dev.sablelightoverhaul.AaHotLaunchModel.width(f.diameter(),length),f.hotProfile().ageSeconds(),entry.seed);return;}
        ClientMissileEffectsApi.exhaust(fade.bind(out,Math.min(1,power)),camera,f.nozzle(),f.backwards(),
            MissileLaunchModel.flameLength(f.diameter(),shapePower),MissileLaunchModel.flameWidth(f.diameter(),shapePower),
            ((level.getGameTime()+partial)/20.)%1,Math.floorMod(entry.seed,64));
    }
}
