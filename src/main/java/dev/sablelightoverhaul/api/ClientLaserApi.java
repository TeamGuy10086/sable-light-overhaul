package dev.sablelightoverhaul.api;

import dev.sablelightoverhaul.client.LaserTestRenderer;
import dev.sablelightoverhaul.lighting.SourceAnchor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/** Client-thread visual ownership. The caller retains all gameplay and network authority. */
public final class ClientLaserApi {
    public static final int VERSION=4;
    private ClientLaserApi() {}
    /** Point and normal are in anchor coordinates: world for terrain, plot coordinates for ships. */
    public record Surface(SourceAnchor anchor,Vec3 point,Vec3 normal) {
        public Surface {
            java.util.Objects.requireNonNull(anchor);
            check(point);check(normal);
            if(normal.lengthSqr()<1e-8)throw new IllegalArgumentException("surface normal");
            normal=normal.normalize();
        }
    }
    public enum Phase { CHARGING, ACTIVE }
    /** Outer RGB; speed is integrated locally, not multiplied into absolute time. Refraction: 0..1. */
    public record Appearance(int rgb,double flowScale,double distortion,double outerRadiusScale,double coreRadiusScale) {
        public static final Appearance DEFAULT=new Appearance(0xff2810,1,0,1,1);
        /** Version 3 binary-compatible constructor. */
        public Appearance(int rgb,double flowScale,double distortion){this(rgb,flowScale,distortion,1,1);}
        public Appearance {
            if(rgb<0||rgb>0xffffff||!Double.isFinite(flowScale)||flowScale<0||flowScale>4
                ||!Double.isFinite(distortion)||distortion<0||distortion>1
                ||!Double.isFinite(outerRadiusScale)||outerRadiusScale<.1||outerRadiusScale>4
                ||!Double.isFinite(coreRadiusScale)||coreRadiusScale<.1||coreRadiusScale>4)
                throw new IllegalArgumentException("beam appearance");
        }
    }

    /** Muzzle and direction are in source anchor coordinates. Length and radius are world blocks.
     * Null surface means no surface effects. The supplied length always bounds the main beam.
     */
    public record Frame(SourceAnchor anchor,Vec3 muzzle,Vec3 direction,double length,double radius,
                        boolean emitting,Surface surface,Phase phase,double power,Appearance appearance) {
        /** Version 1 constructor retains immediate full-power operation. */
        public Frame(SourceAnchor anchor,Vec3 muzzle,Vec3 direction,double length,double radius,
                     boolean emitting,Surface surface){
            this(anchor,muzzle,direction,length,radius,emitting,surface,Phase.ACTIVE,1,Appearance.DEFAULT);
        }
        /** Version 2 binary-compatible constructor. */
        public Frame(SourceAnchor anchor,Vec3 muzzle,Vec3 direction,double length,double radius,
                     boolean emitting,Surface surface,Phase phase,double power){
            this(anchor,muzzle,direction,length,radius,emitting,surface,phase,power,Appearance.DEFAULT);
        }
        /** In CHARGING this value is the charge progress. In ACTIVE it is the visual output power. */
        public double beamPower(){return phase==Phase.ACTIVE?power:0;}
        public double visualOuterRadius(){return radius*appearance.outerRadiusScale();}
        public double visualCoreRadius(){return radius*appearance.coreRadiusScale();}

        public Frame {
            java.util.Objects.requireNonNull(anchor);java.util.Objects.requireNonNull(phase);java.util.Objects.requireNonNull(appearance);
            if(!Double.isFinite(power)||power<0||power>1)throw new IllegalArgumentException("beam power");
            check(muzzle);check(direction);
            if(direction.lengthSqr()<1e-8||!Double.isFinite(length)||length<0||length>512
                ||!Double.isFinite(radius)||radius<.02||radius>4
                )
                throw new IllegalArgumentException("beam geometry");
            direction=direction.normalize();
        }
    }
    @FunctionalInterface public interface Source {
        /** Pure read, called on client/render thread. Return null when source no longer exists. */
        Frame sample(ClientLevel level,float partialTick);
    }
    private static void check(Vec3 value){
        if(value==null||!Double.isFinite(value.x)||!Double.isFinite(value.y)||!Double.isFinite(value.z))
            throw new IllegalArgumentException("nonfinite beam vector");
    }
    /** Register once per source or refresh with the same stable, namespaced ID.
     * True transfers visual ownership, including offscreen drawing and the shutdown tail.
     */
    public static boolean submit(ClientLevel level,Object id,long seed,Source source){
        return LaserTestRenderer.submit(level,id,seed,source);
    }
    /** Explicit shutdown/interest loss. Existing heat and detached particles finish naturally. */
    public static void stop(ClientLevel level,Object id){LaserTestRenderer.stop(level,id);}
}
