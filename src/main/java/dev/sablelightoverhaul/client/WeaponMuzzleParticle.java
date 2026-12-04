package dev.sablelightoverhaul.client;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sablelightoverhaul.WeaponMuzzleModel;
import dev.sablelightoverhaul.api.ClientMissileEffectsApi;
import dev.sablelightoverhaul.api.ClientWeaponMuzzleApi.*;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.world.phys.AABB;

/** The only attached part. Flame stays out of the downsampled smoke capture. */
final class WeaponMuzzleParticle extends TextureSheetParticle {
    private Source source;private Pose pose;
    private final double diameter,born,seed;
    private final int epoch=ClientFlashes.visualEpoch();
    private final MissileLaunchAlpha fade=new MissileLaunchAlpha();
    WeaponMuzzleParticle(ClientLevel level,Pose pose,Source source,double diameter,SpriteSet sprites,double born,long seed){
        super(level,pose.muzzle().x,pose.muzzle().y,pose.muzzle().z);this.pose=pose;this.source=source;this.diameter=diameter;this.born=born;this.seed=(seed^(seed>>>32))&1023;
        lifetime=5;hasPhysics=false;pickSprite(sprites);locate();
    }
    private void sample(float partial){if(source!=null&&Math.max(0,WeaponMuzzleClient.now(partial)-born)<.075){var next=source.sample(level,partial);if(next!=null)pose=next;else source=null;}else source=null;locate();}
    private void locate(){var p=pose.muzzle();setPos(p.x,p.y,p.z);setSize((float)(diameter*14),(float)(diameter*14));setBoundingBox(new AABB(p,p).inflate(diameter*7));}
    @Override public AABB getRenderBoundingBox(float partial){sample(partial);return getBoundingBox();}
    @Override public void remove(){source=null;super.remove();}
    @Override public void tick(){if(++age>=lifetime||epoch!=ClientFlashes.visualEpoch()||!ClientFlashes.effectsEnabled())remove();if(WeaponMuzzleClient.now(0)-born>=.075)source=null;}
    @Override public ParticleRenderType getRenderType(){return MuzzleParticleLayer.TYPE;}
    @Override public void render(VertexConsumer out,Camera camera,float partial){
        if(epoch!=ClientFlashes.visualEpoch()||!ClientFlashes.effectsEnabled())return;
        sample(partial);double seconds=Math.max(0,WeaponMuzzleClient.now(partial)-born);double alpha=WeaponMuzzleModel.fade(seconds,.12);
        if(alpha<=.002)return;out=fade.bind(out,alpha);
        var start=pose.muzzle().add(pose.axis().scale(diameter*.12));
        for(int arm=0;arm<4;arm++)ClientMissileEffectsApi.exhaust(out,camera,start,WeaponMuzzleModel.jet(pose,arm),diameter*5*.7,diameter*.60*.7,seconds,seed*.013+arm*1.731);
    }
}
