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
    interface Renderer {
        void draw(com.mojang.blaze3d.pipeline.RenderTarget target, Matrix4f inverse,
                  java.util.List<Burst> bursts, Vec3 eye, double now, double quality);
    }
    private static Renderer pass;
    private static boolean failed;
    private static Level level;

    private static int epoch;

    @SubscribeEvent
    public static void logout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        bursts.clear();
        level = null;
    }

    // A full queue consumes the event so the legacy renderer cannot bypass its budget.
    static boolean offer(Level world, Vec3 pos, float power, AirEffect.Form form,
                         Vec3 velocity, Vec3 incoming, Vec3 normal, double fragments, double sparks, float diameter) {
        Minecraft mc = Minecraft.getInstance();
        if (failed || !ImpactExplosionConfig.embercloud.get() || !mc.isSameThread()
                || world == null || world != mc.level) return false;
        if (!ClientFlashes.effectsEnabled() || !Double.isFinite(pos.lengthSqr())
                || !(power > 0) || !Float.isFinite(power)) return true;
        if (level != world || epoch != ClientFlashes.visualEpoch()) {
            bursts.clear();
            level = world;
            epoch = ClientFlashes.visualEpoch();
        }
        if (bursts.size() >= MAX_BURSTS) return true;
        Vec3 view = mc.gameRenderer.getMainCamera().getPosition().subtract(pos);
        long seed = ThreadLocalRandom.current().nextLong();
        AirEffect air = form == null ? null : new AirEffect(form, power, velocity, incoming,
                normal, view, seed, fragments, sparks, diameter);
        float radius=Math.clamp(power*(air==null?1.16f:(float)air.form.radius/4),.85f,14f);
        float phase = new java.util.Random(seed).nextFloat(20f);
        bursts.add(new Burst(pos,world.getGameTime(),radius,phase,air));
        return true;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL || failed || bursts.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level || epoch != ClientFlashes.visualEpoch() || !ClientFlashes.effectsEnabled()
                || !ImpactExplosionConfig.enabled.get() || !ImpactExplosionConfig.embercloud.get()) {
            bursts.clear();
            level = null;
            return;
        }
        double now = level.getGameTime() + (double)event.getPartialTick().getGameTimeDeltaPartialTick(true);
        bursts.removeIf(b -> now-b.start >= 100 || now-b.start < -1);
        if (bursts.isEmpty()) return;
        Vec3 eye = event.getCamera().getPosition();
        bursts.sort(Comparator.comparingDouble((Burst b) -> b.pos.distanceToSqr(eye)).reversed());
        Matrix4f inverse = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix()).invert();
        try (var unpack = new LightTileTexture.UnpackState()) {
            boolean airborne=false;
            for(var b:bursts)if(b.air()!=null){airborne=true;break;}
            if(airborne && airPass==null)airPass=new CloudPass(true);
            if(!airborne && pass==null)pass=new CloudPass();
            (airborne?airPass:pass).draw(mc.getMainRenderTarget(), inverse, bursts, eye, now, ImpactExplosionConfig.emberQuality.get());
        } catch (RuntimeException ex) {
            failed = true;
            bursts.clear();
            LogUtils.getLogger().error("Embercloud disabled, future explosions use legacy SLO particles", ex);
        }
    }
}
