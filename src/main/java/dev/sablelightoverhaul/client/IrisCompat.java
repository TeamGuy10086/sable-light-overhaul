package dev.sablelightoverhaul.client;

import java.lang.reflect.Method;
import net.neoforged.fml.ModList;

/**
 * Optional Iris integration, resolved reflectively so Iris stays a non-dependency and none of its
 * classes are touched on a dedicated server. Used only to decide which render stage the GPU light
 * pass runs on: with a shader pack the main framebuffer only holds the final composited image after
 * Iris has finished (the {@code AFTER_LEVEL} stage); without one, opaque terrain is complete at
 * {@code AFTER_CUTOUT_BLOCKS}.
 */
public final class IrisCompat {
    private static boolean resolved;
    private static Object api;
    private static Method isShaderPackInUse;
    private static Method getCurrentPack;
    private static Object lastPack;
    private static boolean thermalDirect;
    private static boolean thermalForward;
    private static PackBridge packBridge = PackBridge.NONE;
    private static boolean isolatedParticles;
    private static Method effectParticleShader;

    private enum PackBridge { NONE, PHOTON, COMPLEMENTARY, MELLOW }

    private IrisCompat() {}

    public static boolean shaderPackInUse() {
        if (!ModList.get().isLoaded("iris")) return false;
        if (!resolved) resolve();
        if (api == null || isShaderPackInUse == null) return false;
        try {
            Object result = isShaderPackInUse.invoke(api);
            return result instanceof Boolean value && value;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            // Stop retrying and fall back to the no-shader path.
            api = null;
            isShaderPackInUse = null;
            com.mojang.logging.LogUtils.getLogger().warn(
                    "Sable Light Overhaul: Iris is present but its shader-pack state could not be read; treating shaders as inactive", ex);
            return false;
        }
    }

    public static boolean sloPackInUse() {
        return bridge() != PackBridge.NONE;
    }

    public static boolean premultipliedParticles() {
        return bridge() == PackBridge.PHOTON;
    }
    public static boolean thermalDirectPack(){return bridge()!=PackBridge.NONE&&thermalDirect;}

    public static boolean thermalForwardPack(){return bridge()!=PackBridge.NONE&&thermalDirect&&thermalForward;}

    public static boolean smokeResolutionPack() { return bridge() != PackBridge.NONE; }

    /** New Sundial adapter: only the SLO-owned layer uses its separate forward MRT program. */
    public static boolean isolatedParticleBridge(){bridge();return shaderPackInUse()&&isolatedParticles;}
    public static net.minecraft.client.renderer.ShaderInstance effectParticleShader(){
        if(isolatedParticleBridge())try{
            if(effectParticleShader==null)effectParticleShader=Class.forName("net.irisshaders.iris.pipeline.programs.ShaderAccess").getMethod("getParticleTranslucentShader");
            Object shader=effectParticleShader.invoke(null);
            if(shader instanceof net.minecraft.client.renderer.ShaderInstance found)return found;
        }catch(ReflectiveOperationException ex){throw new IllegalStateException("Sundial isolated particle bridge unavailable",ex);}
        return net.minecraft.client.renderer.GameRenderer.getParticleShader();
    }

    /** Read Iris' parsed options, so a renamed archive and a pack reload both work. */
    private static PackBridge bridge() {
        if (!shaderPackInUse() || getCurrentPack == null) {isolatedParticles=false;lastPack=null;return PackBridge.NONE;}
        try {
            Object pack = ((java.util.Optional<?>) getCurrentPack.invoke(null)).orElse(null);
            if (pack == lastPack) return packBridge;
            lastPack = pack;
            packBridge = PackBridge.NONE;
            thermalDirect=false;thermalForward=false;
            isolatedParticles=false;
            if (pack == null) return packBridge;
            Object options = pack.getClass().getMethod("getShaderPackOptions").invoke(pack);
            Object set = options.getClass().getMethod("getOptionSet").invoke(options);
            var flags = (java.util.Map<?, ?>) set.getClass().getMethod("getBooleanOptions").invoke(set);
            thermalDirect=flags.containsKey("SLO_THERMAL_DIRECT");
            thermalForward=flags.containsKey("SLO_THERMAL_FORWARD");
            isolatedParticles=flags.containsKey("SLO_ISOLATED_PARTICLES");
            if (flags.containsKey("SLO_COMPLEMENTARY_BRIDGE")) {
                packBridge = PackBridge.COMPLEMENTARY;
            } else if (flags.containsKey("SLO_MELLOW_BRIDGE")) {
                packBridge = PackBridge.MELLOW;
            } else if (flags.containsKey("SLO_TAA_SMOKE") && flags.containsKey("SLO_RT13_ALPHA")) {
                packBridge = PackBridge.PHOTON;
            }
            return packBridge;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            getCurrentPack = null;
            com.mojang.logging.LogUtils.getLogger().warn(
                    "Sable Light Overhaul: Iris shader-pack capabilities could not be read", ex);
            return PackBridge.NONE;
        }
    }

    private static void resolve() {
        resolved = true;
        try {
            Class<?> apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            api = apiClass.getMethod("getInstance").invoke(null);
            isShaderPackInUse = apiClass.getMethod("isShaderPackInUse");
        } catch (ReflectiveOperationException | RuntimeException ex) {
            api = null;
            isShaderPackInUse = null;
            com.mojang.logging.LogUtils.getLogger().warn(
                    "Sable Light Overhaul: Iris API entry point unavailable; treating shaders as inactive", ex);
        }
        try {
            getCurrentPack = Class.forName("net.irisshaders.iris.Iris").getMethod("getCurrentPack");
        } catch (ReflectiveOperationException | RuntimeException ex) {
            com.mojang.logging.LogUtils.getLogger().warn(
                    "Sable Light Overhaul: Iris pack capabilities entry point unavailable", ex);
        }
    }
}
