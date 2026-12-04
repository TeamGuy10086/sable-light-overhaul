package dev.sablelightoverhaul.api;

import dev.sablelightoverhaul.client.SmoothboreMuzzleClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/** Optional client-only entry. Does not send packets, play sounds, or emit an existing cannon group. */
public final class ClientSmoothboreMuzzleApi {
    public static final int VERSION=1;
    private ClientSmoothboreMuzzleApi(){}
    public record Pose(Vec3 muzzle,Vec3 axis){
        public Pose {
            check(muzzle);check(axis);
            if(axis.lengthSqr()<1e-8)throw new IllegalArgumentException("muzzle axis");
            axis=axis.normalize();
        }
    }
    @FunctionalInterface public interface Source {
        /** World-space, current render pose. Return null when source disappears. No mutation or packets. */
        Pose sample(ClientLevel level,float partialTick);
    }
    private static void check(Vec3 v){
        if(v==null||!Double.isFinite(v.x)||!Double.isFinite(v.y)||!Double.isFinite(v.z))throw new IllegalArgumentException("nonfinite pose");
    }
    /** Call once per confirmed visual shot on client thread. shotId must be unique per shot, not emitter.
     * True means claimed (including disabled, budget/distance culled and duplicate shots): do not draw old group.
     * False means unavailable: caller may use its small vanilla fallback. diameter is world blocks.
     */
    public static boolean fire(ClientLevel level,Object shotId,long seed,double diameter,Source source){
        if(shotId==null||source==null||!Double.isFinite(diameter)||diameter<.02||diameter>8)throw new IllegalArgumentException("shot geometry/id");
        return SmoothboreMuzzleClient.fire(level,shotId,seed,diameter,source);
    }
}
