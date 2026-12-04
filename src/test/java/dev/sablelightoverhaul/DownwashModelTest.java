package dev.sablelightoverhaul;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DownwashModelTest {
    private static final Vec3 UP=new Vec3(0,1,0),DOWN=new Vec3(0,-1,0);
    @Test void externalRangeDoesNotChangeHeightIncidenceOrPressure(){
        var base=DownwashModel.profile(new Vec3(.3,-1,0),new Vec3(0,1,0),12,12,2);
        var wider=DownwashModel.styled(base,2.5);
        assertEquals(base.radius()*2.5,wider.radius());assertEquals(base.speed()*2.5,wider.speed());
        assertEquals(base.strength(),wider.strength());assertEquals(base.incidence(),wider.incidence());
        assertEquals(base.lift(),wider.lift());assertEquals(base.normal(),wider.normal());
    }
    @Test void heightDilutesAndSlowsTheFlowWhileBroadeningTheFootprint(){
        var low=DownwashModel.profile(DOWN,UP,3);var high=DownwashModel.profile(DOWN,UP,24);
        assertTrue(low.strength()>high.strength());assertTrue(low.speed()>high.speed());assertTrue(low.radius()<high.radius());
        assertEquals(0,DownwashModel.profile(DOWN,UP,48).strength(),1e-9);
    }
    @Test void glancingFlowStretchesDownstreamAndKeepsBothAxesOnTheSurface(){
        var p=DownwashModel.profile(new Vec3(1,-.5,0),UP,10);
        assertTrue(p.stretch()>1.5);assertTrue(p.downstream().x>.99);
        assertEquals(0,p.outward(.7).dot(UP),1e-9);
        assertEquals(p.stretch(),p.outward(0).length()/p.outward(Math.PI/2).length(),1e-9);
        var opposite=DownwashModel.profile(new Vec3(-1,-.5,0),UP,10);
        assertTrue(opposite.downstream().x<-.99);
    }
    @Test void heightUsesNormalDistanceInsteadOfLongSlantRayLength(){
        var vertical=DownwashModel.profile(DOWN,UP,5);
        var slanted=DownwashModel.profile(new Vec3(Math.sqrt(3),-1,0),UP,10);
        assertEquals(vertical.radius(),slanted.radius(),1e-9);
        assertTrue(slanted.strength()<vertical.strength());
    }
    @Test void motionDeceleratesAndDustFadesInAndOut(){
        assertEquals(0,DownwashModel.travel(0));assertEquals(1,DownwashModel.travel(1),1e-9);
        assertTrue(DownwashModel.travel(.2)-DownwashModel.travel(0)>DownwashModel.travel(.8)-DownwashModel.travel(.6));
        assertEquals(0,DownwashModel.opacity(0));assertEquals(0,DownwashModel.opacity(1));
        assertTrue(DownwashModel.opacity(.2)>.9);
    }
    @Test void sideViewNeverBecomesAThinBladeAndTopViewStaysRound(){
        for(double age:new double[]{0,.2,.6,1}){
            assertTrue(DownwashModel.projectedAspect(age,0)>=.65);
            assertEquals(1,DownwashModel.projectedAspect(age,1),1e-9);
        }
    }
    @Test void externalDiameterAndPowerScaleTheSameGeneratorFlow(){
        var original=DownwashModel.profile(DOWN,UP,8);
        assertEquals(original,DownwashModel.profile(DOWN,UP,8,6,1));
        var larger=DownwashModel.profile(DOWN,UP,16,12,1);
        assertEquals(original.radius()*2,larger.radius(),1e-9);
        assertEquals(original.strength(),larger.strength(),1e-9);
        var stronger=DownwashModel.profile(DOWN,UP,8,6,2);
        assertTrue(stronger.speed()>original.speed());assertTrue(stronger.strength()>original.strength());
        assertEquals(0,DownwashModel.profile(DOWN,UP,8,6,0).strength());
    }
}
