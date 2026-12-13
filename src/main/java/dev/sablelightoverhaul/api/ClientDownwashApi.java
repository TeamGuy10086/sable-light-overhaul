package dev.sablelightoverhaul.api;

import dev.sablelightoverhaul.client.DownwashClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/** Client-only ground dust. Sources own mechanics; SLO owns sampling, smoke and quality control. */
public final class ClientDownwashApi {
    public static final int VERSION=3;
    private ClientDownwashApi(){}
    /** Optional external footprint and puff size; never substitutes for physical rotor diameter. */
    public record Profile(double rangeScale,double particleScale,Integer rgb){
        public Profile(double rangeScale,double particleScale){this(rangeScale,particleScale,null);}
        public Profile{
            if(rgb!=null)rgb=rgb&0xffffff;
            if(!Double.isFinite(rangeScale)||!Double.isFinite(particleScale))throw new IllegalArgumentException("nonfinite downwash style");
            rangeScale=Math.clamp(rangeScale,.1,8);particleScale=Math.clamp(particleScale,.1,8);
        }
    }
    /** World center and blowing direction (toward the ground, not the rotor's upward normal). */
    public record Frame(Vec3 origin,Vec3 direction,double diameter,double power,boolean emitting,Profile profile){
        public Frame(Vec3 origin,Vec3 direction,double diameter,double power,boolean emitting){this(origin,direction,diameter,power,emitting,null);}
        public Frame{
            check(origin);check(direction);
            if(!Double.isFinite(direction.lengthSqr())||direction.lengthSqr()<1e-8||!Double.isFinite(diameter)||diameter<.2||diameter>64
                ||!Double.isFinite(power)||power<0||power>2)throw new IllegalArgumentException("downwash geometry/power");
            direction=direction.normalize();
        }
    }
    @FunctionalInterface public interface Source{
        /** Pure client/render-thread read. Recompute the pose with partial; null unregisters. */
        Frame sample(ClientLevel level,float partial);
    }
    private static void check(Vec3 v){
        if(v==null||!Double.isFinite(v.x)||!Double.isFinite(v.y)||!Double.isFinite(v.z))throw new IllegalArgumentException("nonfinite downwash vector");
    }
    /** Stable ID per rotor. True transfers ground-dust ownership; false means unavailable/capacity. */
    public static boolean submit(ClientLevel level,Object id,long seed,Source source){return DownwashClient.submit(level,id,seed,source);}
    /** Stops new emission; already released dust remains in world space and dissipates. */
    public static void stop(ClientLevel level,Object id){DownwashClient.stop(level,id);}
}
