package dev.sablelightoverhaul.client;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid="sablelightoverhaul", value=Dist.CLIENT)
public final class Embercloud {
    static final int MAX_BURSTS=16; // Also the uniform array length in both volume shaders.
    record Burst(Vec3 pos, double start, float radius, float seed, AirEffect air) {
        Burst(Vec3 pos,double start,float radius,float seed){this(pos,start,radius,seed,null);}
    }
    private static Renderer airPass;
    private static final ArrayList<Burst> bursts = new ArrayList<>();
    // Keep the old column motion, but no sprite registration or atlas submission.
    static final ArrayList<ImpactExplosionSmoke> columns = new ArrayList<>();
    static void column(ImpactExplosionSmoke puff) {
        if(columns.size()<MAX_BURSTS*256) columns.add(puff);
    }

    interface Renderer {
        void draw(int hdr, com.mojang.blaze3d.pipeline.RenderTarget target, Matrix4f inverse,
                  java.util.List<Burst> bursts, Vec3 eye, double now, double quality);
    }
    private static Renderer pass;
    private static boolean failed;
    private static Level level;

    private static int epoch;
    private static final FragmentCollisionAllocation allocation=new FragmentCollisionAllocation();

    @SubscribeEvent
    public static void sweep(net.neoforged.neoforge.client.event.ClientTickEvent.Post e) {
        var mc=Minecraft.getInstance();
        if (mc.isPaused() || mc.level==null || mc.level!=level) return;
        if(!columns.isEmpty()) columns.removeIf(p -> {p.tick(); return !p.isAlive();});
        for (var b:bursts) if (b.air()!=null)
            for (var piece:b.air().bodies) if(!piece.batched)piece.advance(mc.level,mc.levelRenderer.getTicks());
    }

    private static void clear() {
        bursts.clear();
        columns.clear();
    }

    static boolean healthy(){return !failed;}

    @SubscribeEvent
    public static void logout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
        level = null;
    }

    // A full queue consumes the event so the legacy renderer cannot bypass its budget.
    static boolean offer(Level world, Vec3 pos, float power, double visualRadius, AirEffect.Form form,
                         Vec3 velocity, Vec3 incoming, Vec3 normal, double fragments, double sparks, float diameter) {
        return offer(world,pos,power,visualRadius,form,velocity,incoming,normal,fragments,sparks,diameter,0);
    }
    static boolean offer(Level world, Vec3 pos, float power, double visualRadius, AirEffect.Form form,
                         Vec3 velocity, Vec3 incoming, Vec3 normal, double fragments, double sparks, float diameter,int destroyed) {
        Minecraft mc = Minecraft.getInstance();
        if (failed || !ImpactExplosionConfig.embercloud.get() || !mc.isSameThread()
                || world == null || world != mc.level) return false;
        if (!ClientFlashes.effectsEnabled() || !Double.isFinite(pos.lengthSqr())
                || !(power > 0) || !Float.isFinite(power)) return true;
        if (level != world || epoch != ClientFlashes.visualEpoch()) {
            clear();
            level = world;
            epoch = ClientFlashes.visualEpoch();
        }
        if (bursts.size() >= MAX_BURSTS) return true;
        Vec3 view = mc.gameRenderer.getMainCamera().getPosition().subtract(pos);
        long seed = ThreadLocalRandom.current().nextLong();
        AirEffect air = form == null ? null : new AirEffect(form, power, velocity, incoming,
                normal, view, seed, fragments, sparks, diameter,destroyed,ImpactExplosionConfig.airDebrisLimit.get());
        float radius=(float)Math.clamp(visualRadius,.10,16.);
        float phase = new java.util.Random(seed).nextFloat(20f);
        int tick=mc.levelRenderer.getTicks();
        if (air!=null) {
            boolean fw=net.neoforged.fml.ModList.get().isLoaded("flywheel");
            double speed=ImpactExplosionConfig.debrisSpeed.get();
            float setting=ImpactExplosionConfig.debrisSize.get().floatValue();
            Vec3 birth=form==AirEffect.Form.GROUND ? pos.add(0,.22*air.scale,0) : pos;
            for (int i=0;i<air.pieces.length;i++) {
                boolean wake=i<form.trails && ImpactExplosionConfig.debrisTailTicks.get()>0
                    && ImpactExplosionConfig.debrisTailOpacity.get()>0;
                boolean sweep=wake || allocation.next(MuzzleClientConfig.CPU_FRAGMENT_FRACTION.get());
                var body=new EmberFragment(birth,air.pieces[i],tick,wake,sweep,air.fragmentSize(i,setting),speed);
                air.bodies[i]=body;
                body.advance(mc.level,tick);
                if(fw) body.batched=FlywheelDebris.ember(mc.level,body);
            }
        }
        bursts.add(new Burst(pos,tick,radius,phase,air));
        return true;
    }

    private static Matrix4f pending;
    private static Vec3 camera;
    private static double clock;
    private static boolean submitted, reported;

    @SubscribeEvent
    public static void start(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre event) {
        pending=null;
        submitted=false;
    }

    public static boolean wantsPhoton() { return TitanPreview.waiting() || (pending!=null && !submitted); }

    public static void afterScene(int color) {
        if(color<=0)return;
        TitanPreview.submit(color);
        if(pending==null || submitted || level!=Minecraft.getInstance().level)return;
        if (!reported) {
            LogUtils.getLogger().info("Embercloud: drawing in Photon composite1 before exposure and bloom");
            reported=true;
        }
        draw(pending,camera,clock,color);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        boolean capture=event.getStage()==RenderLevelStageEvent.Stage.AFTER_PARTICLES;
        if ((!capture && event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL) || submitted || failed || (bursts.isEmpty() && columns.isEmpty())) return;
        if (capture && (ThermalVision.enabled() || !IrisCompat.shaderPackInUse())) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level || epoch != ClientFlashes.visualEpoch() || !ClientFlashes.effectsEnabled()
                || !ImpactExplosionConfig.enabled.get() || !ImpactExplosionConfig.embercloud.get()) {
            clear();
            level = null;
            return;
        }
        double now = mc.levelRenderer.getTicks() + (double)event.getPartialTick().getGameTimeDeltaPartialTick(true);
        bursts.removeIf(b -> now-b.start >= 100 || now-b.start < -1);
        if (bursts.isEmpty() && columns.isEmpty()) return;
        Vec3 eye = event.getCamera().getPosition();

        Matrix4f inverse = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix()).invert();
        if (capture) {
            if (IrisCompat.premultipliedParticles()) { pending=inverse; camera=eye; clock=now; }
            return;
        }
        draw(inverse,eye,now,0);
    }

    private static void draw(Matrix4f inverse, Vec3 eye, double now, int hdr) {
        var mc=Minecraft.getInstance();
        bursts.sort(Comparator.comparingDouble((Burst b) -> b.pos.distanceToSqr(eye)).reversed());
        try (var unpack = new LightTileTexture.UnpackState()) {
            boolean airborne=!columns.isEmpty();
            for(var b:bursts)if(b.air()!=null){airborne=true;break;}
            if(airborne && airPass==null)airPass=new CloudPass(true);
            if(!airborne && pass==null)pass=new CloudPass();
            (airborne?airPass:pass).draw(hdr,mc.getMainRenderTarget(), inverse, bursts, eye, now, ImpactExplosionConfig.emberQuality.get());
            submitted=true;
        } catch (CloudPass.MissingTarget incompatible) {
            pending=null; // AFTER_LEVEL fallback
        } catch (RuntimeException ex) {
            failed = true;
            clear();
            LogUtils.getLogger().error("Embercloud disabled, future explosions use legacy SLO particles", ex);
        }
    }
}
