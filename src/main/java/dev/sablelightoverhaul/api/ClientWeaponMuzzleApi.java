package dev.sablelightoverhaul.api;

import dev.sablelightoverhaul.client.WeaponMuzzleClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/** Independent additive weapon profiles. Does not cancel another muzzle group or send gameplay events. */
public final class ClientWeaponMuzzleApi {
    public static final int VERSION=1;
    private ClientWeaponMuzzleApi(){}
    public enum Profile {
        AA_HEAVY_AUTOCANNON(.180668,1.25,.20,1.1,12),
        GROUND_MAIN_CANNON(.269496,3.3,.30,1.6,0);
        public final double referenceDiameter,ringRadius,ringLife,refraction;
        public final int smokeCount;
        Profile(double diameter,double radius,double life,double refraction,int smoke){referenceDiameter=diameter;ringRadius=radius;ringLife=life;this.refraction=refraction;smokeCount=smoke;}
        public double radius(double diameter){return ringRadius*Math.clamp(diameter/referenceDiameter,.5,2);}
    }
    public record Pose(Vec3 muzzle,Vec3 axis,Vec3 up){
        public Pose(Vec3 muzzle,Vec3 axis){this(muzzle,axis,new Vec3(0,1,0));}
        public Pose {
            finite(muzzle);finite(axis);finite(up);
            if(axis.lengthSqr()<1e-8||!Double.isFinite(axis.lengthSqr()))throw new IllegalArgumentException("muzzle axis");
            axis=axis.normalize();up=up.subtract(axis.scale(up.dot(axis)));
            if(up.lengthSqr()<1e-8){var fallback=Math.abs(axis.y)>.9?new Vec3(1,0,0):new Vec3(0,1,0);up=fallback.subtract(axis.scale(fallback.dot(axis)));}
            up=up.normalize();
        }
        public Vec3 side(){return axis.cross(up).normalize();}
    }
    private static void finite(Vec3 v){if(v==null||!Double.isFinite(v.x)||!Double.isFinite(v.y)||!Double.isFinite(v.z)||!Double.isFinite(v.lengthSqr()))throw new IllegalArgumentException("muzzle pose");}
    @FunctionalInterface public interface Source {Pose sample(ClientLevel level,float partialTick);}
    /** CLIENT THREAD, once per shot. diameter is the real opening's FULL world width.
     * True claims this added group (also duplicate/off/budget). It never disables a legacy core.
     * GROUND_MAIN_CANNON adds only the larger invisible refraction ring; AA also adds X jets/thin smoke.
     * Refraction requires the matching shader patch; no luminous/opaque ring fallback is drawn. */
    public static boolean fire(ClientLevel level,Object stableShotId,long seed,double diameter,Profile profile,Source source){
        if(stableShotId==null||source==null||profile==null||!Double.isFinite(diameter)||diameter<.02||diameter>8)throw new IllegalArgumentException("weapon muzzle shot");
        return WeaponMuzzleClient.fire(level,stableShotId,seed,diameter,profile,source);
    }
}
