package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.lighting.ParticleFade;
import dev.sablelightoverhaul.lighting.SmokeParticleData;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;

/**
 * A smoke vent's puff: the vanilla frames with this mod's own opacity and fade.
 *
 * <p>Two page fields drive it -- how thick the plume leaves the pipe and how much of its life it spends
 * thinning out (see {@link ParticleFade}) -- neither of which the vanilla particle it replaces could be
 * told. Motion remains vanilla-like and collision-free. When the owned smoke layer is available,
 * the same single atlas quad joins the shared resolution budget; otherwise it retains the vanilla
 * translucent sheet fallback.
 */
public final class SmokeParticle extends WindborneParticle {
    /** Upward acceleration per tick: what turns a puff into a plume once the vent's own speed is spent. */
    private static final float BUOYANCY = 0.002F;

    private final SpriteSet sprites;
    private final float baseOpacity;
    private final float fade;

    private SmokeParticle(ClientLevel level, double x, double y, double z,
                          double vx, double vy, double vz, SpriteSet sprites, SmokeParticleData data) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.quadSize = Math.min(Math.max(data.size(), 0.05F), 16.0F);
        this.lifetime = Math.min(Math.max(data.lifetime(), 2), 1200);
        this.baseOpacity = Math.min(Math.max(data.opacity(), 0.02F), 1.0F);
        this.fade = Math.min(Math.max(data.fade(), 0.02F), 1.0F);
        // Vanilla's gravity stays off: a vent's smoke is carried by the air, and this class adds the
        // only vertical acceleration it gets. Air drag is what stops the jet's own speed.
        this.gravity = 0.0F;
        this.friction = 0.96F;
        this.hasPhysics = false;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        int c = data.color();
        this.rCol = ((c >> 16) & 0xFF) / 255.0F;
        this.gCol = ((c >> 8) & 0xFF) / 255.0F;
        this.bCol = (c & 0xFF) / 255.0F;
        this.setAlpha(this.baseOpacity);
        this.setSpriteFromAge(sprites);
    }

    @Override public void tick() {
        super.tick();
        this.yd += BUOYANCY;
        float progress = this.lifetime <= 0 ? 1.0F : (float) this.age / this.lifetime;
        this.setAlpha(ParticleFade.alpha(progress, this.baseOpacity, this.fade));
        this.setSpriteFromAge(this.sprites);
    }

    @Override public ParticleRenderType getRenderType() {
        return MuzzleParticleLayer.ribbonReady()?MuzzleParticleLayer.TYPE:ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override public void render(com.mojang.blaze3d.vertex.VertexConsumer out,net.minecraft.client.Camera camera,float partial) {
        if (ThermalVision.enabled()) return;
        if(!MuzzleParticleLayer.ribbonReady()){super.render(out,camera,partial);return;}
        if(SmokeResolution.capture(this))return;
        float size=getQuadSize(partial);
        MuzzleSmokeMesh.draw(out,camera,x,y,z,xo,yo,zo,partial,size,
            net.minecraft.util.Mth.lerp(partial,oRoll,roll),getU0(),getU1(),getV0(),getV1(),
            rCol,gCol,bCol,alpha,MuzzleParticleLayer.markLight(getLightColor(partial),false));
    }

    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(float partial) {
        return new net.minecraft.world.phys.AABB(x,y,z,x,y,z).inflate(getQuadSize(partial));
    }

    /** Registered from {@code ClientBootstrap}; the frames come from {@code particles/smoke.json}. */
    public static final class Provider implements ParticleProvider<SmokeParticleData> {
        private final SpriteSet sprites;
        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }
        @Override public SmokeParticle createParticle(SmokeParticleData data, ClientLevel level,
                                                      double x, double y, double z,
                                                      double vx, double vy, double vz) {
            return new SmokeParticle(level, x, y, z, vx, vy, vz, sprites, data);
        }
    }
}
