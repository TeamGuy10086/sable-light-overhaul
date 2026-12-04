package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sablelightoverhaul.FlashPayload;
import dev.sablelightoverhaul.SableLightOverhaul;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Uses the existing explosion-light event, including ordinary radius-six explosions. */
final class ExplosionImpactGlow extends Particle {
    private final double radius,power;
    private final int epoch=ClientFlashes.visualEpoch();
    private static ClientLevel owner;
    private static long tick;
    private static int count;
    static void receive(ClientLevel level,FlashPayload payload){
        if(owner!=level||tick!=level.getGameTime()){owner=level;tick=level.getGameTime();count=0;}
        if(count++>=32)return;
        Minecraft.getInstance().particleEngine.add(new ExplosionImpactGlow(level,payload));
    }
    private ExplosionImpactGlow(ClientLevel level,FlashPayload payload){
        super(level,payload.x(),payload.y(),payload.z());
        radius=Math.clamp(payload.plumeSize()*.15,.4,2.5);
        power=Math.clamp(Math.sqrt(payload.charge())*.22,.15,.8);
        lifetime=8;hasPhysics=false;
        setSize((float)(radius*4),(float)(radius*4));
    }
    @Override public ParticleRenderType getRenderType(){return MuzzleParticleLayer.TYPE;}
    @Override public void tick(){
        if(Minecraft.getInstance().level!=level||!ClientFlashes.effectsEnabled()||epoch!=ClientFlashes.visualEpoch()||++age>=lifetime)remove();
    }
    @Override public void render(VertexConsumer out,Camera camera,float partial){
        var atlas=(TextureAtlas)Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
        var sprite=atlas.getSprite(ResourceLocation.fromNamespaceAndPath(SableLightOverhaul.ID,"volume_white"));
        var material=new LaserTestRenderer.Material((sprite.getU0()+sprite.getU1())*.5f,
            (sprite.getV0()+sprite.getV1())*.5f,LightTexture.FULL_BRIGHT);
        double energy=Math.clamp(1-(age+partial)/lifetime,0,1);
        PlasmaGlare.draw(out,material,new net.minecraft.world.phys.Vec3(x,y,z).subtract(camera.getPosition()),
            radius,power*energy*energy);
    }
}
