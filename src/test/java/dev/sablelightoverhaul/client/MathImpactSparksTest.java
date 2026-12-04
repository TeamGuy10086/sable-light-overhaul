package dev.sablelightoverhaul.client;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MathImpactSparksTest {
    @Test void sprayFacesOutwardAndKeepsGrazingTangentsAcrossRotatedSurfaces() {
        for(Vec3 n:new Vec3[]{new Vec3(0,1,0),new Vec3(1,0,0),new Vec3(.3,.7,.4).normalize()}) {
            Vec3 tangent=n.cross(new Vec3(0,0,1)).normalize();
            for(int sign:new int[]{-1,1}) for(double grazing:new double[]{0,.6,.99}) {
                Vec3 incoming=tangent.scale(sign*grazing).subtract(n.scale(Math.sqrt(1-grazing*grazing)));
                for(int i=0;i<100;i++) {
                    Vec3 v=MathImpactSparks.velocity(incoming,n,1,i*.17,1);
                    assertTrue(v.dot(n)>0);
                    assertTrue(v.distanceTo(MathImpactSparks.velocity(incoming,n.scale(-1),1,i*.17,1))<1e-7);
                    if(grazing>.9)assertTrue(v.dot(tangent)*sign>0);
                    assertTrue(v.length()<=.850001);
                }
            }
        }
    }
    @Test void configuredSpeedAndSpreadControlTheSprayWithoutHiddenClamps() {
        Vec3 incoming=new Vec3(.9,-.3,0),normal=new Vec3(0,1,0);
        Vec3 stopped=MathImpactSparks.velocity(incoming,normal,1,1,1,0,.45);
        assertEquals(0,stopped.length(),1e-8);
        Vec3 small=MathImpactSparks.velocity(incoming,normal,1,1,.5,1,.45);
        Vec3 large=MathImpactSparks.velocity(incoming,normal,1,1,.5,4,.45);
        assertEquals(small.length()*4,large.length(),1e-8);
        Vec3 narrow=MathImpactSparks.velocity(incoming,normal,1,1,.5,1,0);
        Vec3 wide=MathImpactSparks.velocity(incoming,normal,1,1,.5,1,2);
        assertEquals(0,narrow.z,1e-8);
        assertTrue(Math.abs(wide.z)>.1);
        assertTrue(wide.dot(normal)>0);
    }
}
