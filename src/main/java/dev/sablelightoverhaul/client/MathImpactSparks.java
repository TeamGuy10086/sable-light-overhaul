package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.lighting.ImpactParticleData;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/** Short surface spray for authoritative mathematical autocannon contacts. */
public final class MathImpactSparks {
    private MathImpactSparks() {}

    static Vec3 normal(Vec3 incoming,Vec3 surface) {
        Vec3 n=surface.normalize();
        return incoming.dot(n)>0?n.scale(-1):n;
    }

    static Vec3 velocity(Vec3 incoming,Vec3 surface,double radial,double angle,double variation) {
        return velocity(incoming,surface,radial,angle,variation,.65,.45);
    }

    static Vec3 velocity(Vec3 incoming,Vec3 surface,double radial,double angle,double variation,
                         double speed,double spread) {
        Vec3 n=normal(incoming,surface);
        Vec3 direction=incoming.normalize();
        Vec3 along=direction.subtract(n.scale(direction.dot(n)));
        double grazing=along.length();
        Vec3 tangent=grazing>1e-6?along.scale(1/grazing):
            n.cross(Math.abs(n.y)>.9?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        Vec3 across=n.cross(tangent);
        double slide=Math.clamp((grazing-.35)/.6,0,1);
        double width=radial*spread/.45;
        double alongSpray=slide*.65+Math.cos(angle)*width*(.65-.50*slide);
        if(slide>.5)alongSpray=Math.max(.05,alongSpray);
        Vec3 planar=tangent.scale(alongSpray)
            .add(across.scale(Math.sin(angle)*width*(.65-.45*slide)));
        Vec3 shot=planar.add(n.scale(.20+.30*(1-slide)));
        return shot.normalize().scale(speed*(.7+.6*variation));
    }

    public static void fire(ClientLevel level,Vec3 point,Vec3 incoming,Vec3 surface) {
        if(!ExtraConfig.AP_ENABLED.get()||incoming.lengthSqr()<1e-8||surface.lengthSqr()<1e-8)return;
        int count=ExtraConfig.AP_HIT_COUNT.get();
        double speed=ExtraConfig.AP_HIT_SPEED.get(),spread=ExtraConfig.AP_HIT_SPREAD.get();
        int lifetime=ExtraConfig.AP_HIT_LIFE.get().intValue();
        Vec3 origin=point.add(normal(incoming,surface).scale(.035));
        for(int i=0;i<count;i++){
            Vec3 shot=velocity(incoming,surface,Math.sqrt(level.random.nextDouble()),
                level.random.nextDouble()*Math.PI*2,level.random.nextDouble(),speed,spread);
            var data=new ImpactParticleData(ExtraConfig.AP_HIT_SIZE.get().floatValue(),
                ExtraConfig.AP_COLOR.get(),lifetime,ExtraConfig.AP_BOUNCE.get().floatValue(),ImpactParticleData.STREAK,1);
            level.addParticle(data,true,origin.x,origin.y,origin.z,shot.x,shot.y,shot.z);
        }
    }

}
