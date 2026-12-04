package dev.sablelightoverhaul.client;
import dev.sablelightoverhaul.HostileShellPayload.Model;
import net.minecraft.world.phys.Vec3;
/** Authored model-center anchors, not collision radii. Positive model Z is the nose. */
final class ShellVisualGeometry {
    private ShellVisualGeometry(){}
    static boolean drake(Model model){return model==Model.DRAKE_HE||model==Model.DRAKE_AP;}
    static double rear(Model model){return model==Model.DRAKE_HE?1.5431:model==Model.DRAKE_AP?.472146:0;}
    static Vec3 tail(Model model,Vec3 center,Vec3 heading){
        return heading.lengthSqr()<1e-12?center:center.subtract(heading.normalize().scale(rear(model)));
    }
    static double rear(String type,Vec3 heading,Vec3 cameraSide,Vec3 cameraUp){
        if(type==null)return 0;
        var model=Model.forType(type);if(drake(model))return rear(model);
        return switch(type){
            // CBC projectile_block is 10x16x10 pixels, centered by the native renderer.
            case "createbigcannons:he_shell","createbigcannons:ap_shell","createbigcannons:ap_shot" -> .5;
            // CBC 16x16 shrapnel alpha bounds are [6,10)^2 inside a 1x1 billboard (MG halves it).
            case "createbigcannons:ap_autocannon","createbigcannons:flak_autocannon" -> billboardRear(.125,heading,cameraSide,cameraUp);
            case "createbigcannons:machine_gun_bullet" -> billboardRear(.0625,heading,cameraSide,cameraUp);
            default -> 0;
        };
    }
    private static double billboardRear(double half,Vec3 heading,Vec3 side,Vec3 up){
        var axis=heading.normalize();return half*(Math.abs(axis.dot(side))+Math.abs(axis.dot(up)));
    }
    static boolean canClaim(Model model,Model tracked,boolean rendererReady,boolean fresh,boolean directionReady){
        return model!=null&&model==tracked&&rendererReady&&fresh&&directionReady;
    }
}
