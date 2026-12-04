package dev.sablelightoverhaul;
import dev.sablelightoverhaul.api.ClientWeaponMuzzleApi.Pose;
import net.minecraft.world.phys.Vec3;
public final class WeaponMuzzleModel {
    private WeaponMuzzleModel(){}
    public static Vec3 jet(Pose pose,int arm){
        double angle=Math.PI*.25+arm*Math.PI*.5;
        return pose.axis().scale(.55).add(pose.side().scale(Math.cos(angle)*.85)).add(pose.up().scale(Math.sin(angle)*.85)).normalize();
    }
    public static double ringRadius(double maximum,double age,double life){double t=Math.clamp(age/life,0,1);return maximum*(1-Math.pow(1-t,1.8));}
    public static double fade(double age,double life){double t=Math.clamp(age/life,0,1);return (1-t)*(1-t);}
    public static double smokeTravel(double seconds){return -Math.expm1(-1.9*Math.max(0,seconds))/1.9;}
    /** Reference plane hit used by geometry checks. No sphere or camera-facing billboard. */
    public static double planeHit(Vec3 centerRelative,Vec3 normal,Vec3 ray){
        double denom=ray.dot(normal);if(Math.abs(denom)<.015)return -1;
        double t=centerRelative.dot(normal)/denom;return t>.03?t:-1;
    }
}
