package dev.sablelightoverhaul;

import dev.sablelightoverhaul.api.ClientMissileLaunchApi.Frame;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MissileLaunchModelTest {
    @Test void explicitZeroCloudPreservesTheFlameAndLegacyNull(){
        var at=new net.minecraft.world.phys.Vec3(1,2,3);var axis=new net.minecraft.world.phys.Vec3(0,-1,0);
        var zero=new dev.sablelightoverhaul.api.ClientMissileLaunchApi.SmokeProfile(at,axis,1,0,3);
        var frame=new dev.sablelightoverhaul.api.ClientMissileLaunchApi.Frame(at,axis,1,1,true,zero);
        assertEquals(0,frame.smoke().count());assertTrue(frame.emitting());assertEquals(1,frame.power());
        var state=new MissileLaunchModel.State();assertTrue(state.update(0,frame.power(),frame.emitting()));assertEquals(1,state.energy(.1));
        assertNull(new dev.sablelightoverhaul.api.ClientMissileLaunchApi.Frame(at,axis,1,1,true).smoke());
        for(int count:new int[]{1,64,96})assertEquals(count,new dev.sablelightoverhaul.api.ClientMissileLaunchApi.SmokeProfile(at,axis,1,count,3).count());
        for(int count:new int[]{-1,97})assertThrows(IllegalArgumentException.class,()->new dev.sablelightoverhaul.api.ClientMissileLaunchApi.SmokeProfile(at,axis,1,count,3));
    }
    @Test void onlyFirstRealIgnitionReleasesSmoke(){
        var s=new MissileLaunchModel.State();
        assertFalse(s.update(0,1,false));assertFalse(s.update(1,0,true));assertFalse(s.finished(1));
        assertTrue(s.update(2,1,true));assertFalse(s.update(2.01,1,true));
        s.update(3,1,false);assertFalse(s.update(3.01,1,true));assertTrue(s.ignited());
    }
    @Test void shutdownFadesOpacitySmoothlyAndRepeatedStopCannotExtendIt(){
        var s=new MissileLaunchModel.State();s.update(1,1.5,true);s.stop(2);s.stop(2.08);
        assertEquals(1.5,s.energy(2),1e-9);assertEquals(.75,s.energy(2.075),1e-9);
        assertEquals(0,s.energy(2.16),1e-9);assertTrue(s.finished(2.16));
    }
    @Test void detachedGasBrakesExpandsAndFinishes(){
        double step=Double.POSITIVE_INFINITY,last=0;
        for(int i=1;i<80;i++){double next=MissileLaunchModel.travel(i*.05);assertTrue(next>=last&&next<=1);assertTrue(next-last<step);step=next-last;last=next;}
        assertTrue(MissileLaunchModel.radius(.5)>MissileLaunchModel.radius(0));
        assertEquals(0,MissileLaunchModel.opacity(2,2));assertTrue(MissileLaunchModel.opacity(.25,2)>.5);
    }
    @Test void smokeCountAndShortFlameGeometryStayBounded(){
        for(long seed=-100;seed<=100;seed++){int count=MissileLaunchModel.smokeCount(seed);assertTrue(count>=8&&count<=12);}
        assertEquals(2.75,MissileLaunchModel.flameLength(1,1));assertTrue(MissileLaunchModel.flameWidth(1,2)<.6);
    }
    @Test void frameNormalizesBackwardsAndRejectsBadInputs(){
        var f=new Frame(new Vec3(100,20,300),new Vec3(0,0,-20),.4,1,true);
        assertEquals(new Vec3(0,0,-1),f.backwards());assertEquals(100,f.nozzle().x);
        assertThrows(IllegalArgumentException.class,()->new Frame(Vec3.ZERO,Vec3.ZERO,.4,1,true));
        assertThrows(IllegalArgumentException.class,()->new Frame(Vec3.ZERO,new Vec3(1,0,0),.01,1,true));
        assertThrows(IllegalArgumentException.class,()->new Frame(Vec3.ZERO,new Vec3(1,0,0),1,Double.NaN,true));
        assertThrows(IllegalArgumentException.class,()->new Frame(Vec3.ZERO,new Vec3(1,0,0),5,1,true));
    }
    @Test void independentSmokeDoesNotChangeNozzleFlameAndKeepsLegacyConstructor(){
        var nozzle=new Vec3(10,20,30);var hatch=new Vec3(10,24,30);
        var legacy=new Frame(nozzle,new Vec3(0,-1,0),.3,1,true);
        assertNull(legacy.smoke());
        var smoke=new dev.sablelightoverhaul.api.ClientMissileLaunchApi.SmokeProfile(hatch,new Vec3(0,1,0),1.2,32,3);
        var upgraded=new Frame(nozzle,new Vec3(0,-1,0),.3,1,true,smoke);
        assertEquals(legacy.nozzle(),upgraded.nozzle());assertEquals(legacy.diameter(),upgraded.diameter());
        assertEquals(legacy.backwards(),upgraded.backwards());assertEquals(hatch,upgraded.smoke().origin());
        assertEquals(32,upgraded.smoke().count());
        assertThrows(IllegalArgumentException.class,()->new dev.sablelightoverhaul.api.ClientMissileLaunchApi.SmokeProfile(hatch,new Vec3(0,1,0),1,97,3));
        assertThrows(IllegalArgumentException.class,()->new dev.sablelightoverhaul.api.ClientMissileLaunchApi.SmokeProfile(hatch,new Vec3(0,1,0),Double.NaN,32,3));
    }
}
