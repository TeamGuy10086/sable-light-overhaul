package dev.sablelightoverhaul;

import net.minecraft.world.phys.Vec3;

/** Visual ground-jet approximation. Distances are blocks, time is seconds; no fluid solver. */
public final class DownwashModel {
    private DownwashModel() {}
    public record Profile(Vec3 normal, Vec3 downstream, Vec3 side, double radius, double stretch,
                          double strength, double speed, double lift, double incidence) {
        public Vec3 outward(double angle) {
            return downstream.scale(Math.cos(angle)*stretch).add(side.scale(Math.sin(angle)));
        }
    }
    public static Profile profile(Vec3 axis, Vec3 normal, double distance) {
        axis=axis.normalize(); normal=normal.normalize();
        double incidence=Math.max(0,-axis.dot(normal));
        double height=Math.max(0,distance)*incidence;
        double proximity=Math.max(0,1-height/40);
        double strength=proximity*proximity*(.3+.7*incidence);
        Vec3 tangent=axis.subtract(normal.scale(axis.dot(normal)));
        Vec3 downstream=tangent.lengthSqr()>1e-8?tangent.normalize():
            (Math.abs(normal.y)<.9?normal.cross(new Vec3(0,1,0)):new Vec3(1,0,0)).normalize();
        return new Profile(normal,downstream,normal.cross(downstream).normalize(),
            2.2+Math.min(24,height)*.12,1+1.4*(1-incidence),strength,
            3+7*proximity,.45+.7*proximity,incidence);
    }
    /** Six-block rotor is the original generator reference. The block and API share one flow. */
    public static Profile profile(Vec3 axis,Vec3 normal,double distance,double diameter,double power){
        double scale=diameter/6.;var base=profile(axis,normal,distance/scale);
        double speed=Math.sqrt(scale*Math.max(0,power));
        return new Profile(base.normal,base.downstream,base.side,base.radius*scale,base.stretch,
            base.strength*power,base.speed*speed,base.lift*speed,base.incidence);
    }
    /** External visual range only: incidence, physical diameter and pressure remain unchanged. */
    public static Profile styled(Profile p,double range){
        return new Profile(p.normal,p.downstream,p.side,p.radius*range,p.stretch,p.strength,p.speed*range,p.lift,p.incidence);
    }
    /** Fast initial sweep, then deceleration. Never reverses at the end of life. */
    public static double travel(double age) { return (1-Math.exp(-2.6*Math.max(0,age)))/(1-Math.exp(-2.6)); }
    public static double opacity(double age) {
        double in=Math.min(1,Math.max(0,age)/.12),out=Math.min(1,Math.max(0,(1-age)/.55));
        return in*in*(3-2*in)*out*out*(3-2*out);
    }
    /** A squat rounded cloud, rather than a thin sheet whose long axis can turn upright. */
    public static double projectedAspect(double age,double verticalViewFraction){
        double side=.65+.25*Math.clamp(age,0,1);
        double vertical=Math.clamp(verticalViewFraction,0,1);
        return Math.sqrt(side*side*(1-vertical)+vertical);
    }
}
