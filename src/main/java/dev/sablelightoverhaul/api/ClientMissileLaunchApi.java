package dev.sablelightoverhaul.api;

import dev.sablelightoverhaul.client.MissileLaunchClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/** Optional CLIENT-THREAD launch presentation. Does not replace trails, glow, light, sound or damage. */
public final class ClientMissileLaunchApi {
    public static final int VERSION=3;
    private ClientMissileLaunchApi(){}
    /** Independent ignition cloud. World origin is sampled once, never attached to the flying missile.
     * Diameter is a smoke scale in blocks, count is before the shared global budget; zero explicitly disables this cloud only. Life is seconds. */
    public record SmokeProfile(Vec3 origin,Vec3 direction,double diameter,int count,double life){
        public SmokeProfile {
            check(origin);check(direction);
            if(!Double.isFinite(direction.lengthSqr())||direction.lengthSqr()<1e-8)throw new IllegalArgumentException("ignition smoke direction");
            direction=direction.normalize();
            if(!Double.isFinite(diameter)||diameter<.02||diameter>12||count<0||count>96
                ||!Double.isFinite(life)||life<.25||life>8)throw new IllegalArgumentException("ignition smoke profile");
        }
    }
    /** World-space nozzle and backwards=-noseForward. diameter is FULL world-block diameter. */
    public record HotLaunchProfile(double boostLength,double sustainLength,double boostSeconds,double ageSeconds){
        public HotLaunchProfile {
            if(!Double.isFinite(boostLength)||boostLength<.1||boostLength>24||!Double.isFinite(sustainLength)||sustainLength<.1||sustainLength>boostLength
                ||!Double.isFinite(boostSeconds)||boostSeconds<.05||boostSeconds>3||!Double.isFinite(ageSeconds)||ageSeconds<0)
                throw new IllegalArgumentException("hot launch profile");
        }
    }
    public record Frame(Vec3 nozzle,Vec3 backwards,double diameter,double power,boolean emitting,SmokeProfile smoke,HotLaunchProfile hotProfile){
        public Frame(Vec3 nozzle,Vec3 backwards,double diameter,double power,boolean emitting,SmokeProfile smoke){this(nozzle,backwards,diameter,power,emitting,smoke,null);}
        /** v1 binary-compatible constructor, retaining the original 8..12-puff nozzle cloud. */
        public Frame(Vec3 nozzle,Vec3 backwards,double diameter,double power,boolean emitting){this(nozzle,backwards,diameter,power,emitting,null,null);}
        public Frame {
            check(nozzle);check(backwards);
            if(!Double.isFinite(backwards.lengthSqr())||backwards.lengthSqr()<1e-8||!Double.isFinite(diameter)||diameter<.02||diameter>4
                ||!Double.isFinite(power)||power<0||power>2)throw new IllegalArgumentException("launch geometry/power");
            backwards=backwards.normalize();
        }
    }
    @FunctionalInterface public interface Source {
        /** Pure read, current render pose; return null when missile/world is gone. */
        Frame sample(ClientLevel level,float partialTick);
    }
    private static void check(Vec3 v){
        if(v==null||!Double.isFinite(v.x)||!Double.isFinite(v.y)||!Double.isFinite(v.z))throw new IllegalArgumentException("nonfinite launch pose");
    }
    /** Register once or refresh the same stable missile ID. True claims the effect, including budget/distance
     * culling and duplicate submissions; false permits caller fallback. Do not submit again with a new ID per frame.
     */
    public static boolean submit(ClientLevel level,Object stableMissileId,long seed,Source source){
        if(stableMissileId==null||source==null)throw new IllegalArgumentException("missile id/source");
        return MissileLaunchClient.submit(level,stableMissileId,seed,source);
    }
    /** Fade the last short flame in .15s; emitted smoke finishes independently. Idempotent. */
    public static void stop(ClientLevel level,Object stableMissileId){MissileLaunchClient.stop(level,stableMissileId);}
}
