package dev.sablelightoverhaul;

import dev.sablelightoverhaul.api.ClientSmoothboreMuzzleApi.Pose;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SmoothboreMuzzleModelTest {
    @Test void shortTravelDeceleratesAndRemainsBounded(){
        double previous=0,previousStep=Double.POSITIVE_INFINITY;
        for(int i=1;i<=100;i++){
            double at=SmoothboreMuzzleModel.travel(i*.05),step=at-previous;
            assertTrue(at<=1&&at>=previous);assertTrue(step<previousStep);
            previous=at;previousStep=step;
        }
        assertTrue(SmoothboreMuzzleModel.travel(.4)>.9);
    }
    @Test void centerClearsBeforeRimAndBothEndAtZero(){
        assertTrue(SmoothboreMuzzleModel.alpha(.3,1.8,true)<.13);
        assertEquals(1,SmoothboreMuzzleModel.alpha(.3,1.8,false));
        assertEquals(0,SmoothboreMuzzleModel.alpha(1.8,1.8,false));
        assertEquals(0,SmoothboreMuzzleModel.alpha(2,1.8,true));
    }
    @Test void cloudExpandsQuicklyWithoutUnboundedGrowth(){
        assertEquals(1,SmoothboreMuzzleModel.growth(0));
        assertTrue(SmoothboreMuzzleModel.growth(.3)>3);
        assertTrue(SmoothboreMuzzleModel.growth(10)<=3.6);
    }
    @Test void sourcePoseUsesNormalizedWorldAxisAndRejectsInvalidGeometry(){
        var p=new Pose(new Vec3(100,50,-200),new Vec3(0,0,12));
        assertEquals(1,p.axis().length(),1e-9);assertEquals(100,p.muzzle().x);
        assertThrows(IllegalArgumentException.class,()->new Pose(Vec3.ZERO,Vec3.ZERO));
        assertThrows(IllegalArgumentException.class,()->new Pose(new Vec3(Double.NaN,0,0),new Vec3(1,0,0)));
    }
}
