package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.api.ClientLaserApi;
import dev.sablelightoverhaul.lighting.SourceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlasmaAppearanceTest {
    @Test void v1AndV2ConstructorsKeepTheLegacyLook(){
        var anchor=new SourceAnchor(null,BlockPos.ZERO);
        var v1=new ClientLaserApi.Frame(anchor,Vec3.ZERO,new Vec3(1,0,0),20,.9,true,null);
        var v2=new ClientLaserApi.Frame(anchor,Vec3.ZERO,new Vec3(1,0,0),20,.9,true,null,ClientLaserApi.Phase.ACTIVE,1);
        assertEquals(ClientLaserApi.Appearance.DEFAULT,v1.appearance());assertEquals(v1.appearance(),v2.appearance());
        assertEquals(0,v1.appearance().distortion());
    }
    @Test void appearanceRejectsInvalidInputs(){
        for(double invalid:new double[]{Double.NaN,Double.POSITIVE_INFINITY,-1,5})
            assertThrows(IllegalArgumentException.class,()->new ClientLaserApi.Appearance(0xff0000,invalid,.5));
        assertThrows(IllegalArgumentException.class,()->new ClientLaserApi.Appearance(0x1000000,1,0));
        assertThrows(IllegalArgumentException.class,()->new ClientLaserApi.Appearance(0xff0000,1,1.1));
    }
    @Test void speedChangeIsContinuousAndDoesNotScaleAbsoluteTime(){
        var clock=new PlasmaFlowClock();assertEquals(100,clock.sample(100,.66));
        assertEquals(100.66,clock.sample(101,.66),1e-9);
        assertEquals(101.66,clock.sample(102,1),1e-9);
        assertEquals(101.66,clock.sample(102,4),1e-9);
        assertEquals(101.66,clock.sample(103,0),1e-9);
    }
    @Test void tintChangesTheFringeButPreservesWhiteCores(){
        assertEquals(0xffffff,PlasmaPalette.tint(0xffffff,0x2080ff));
        assertEquals(0x2080ff,PlasmaPalette.tint(0xff0000,0x2080ff));
        assertEquals(0xffb343,PlasmaPalette.tint(0xffb343,PlasmaPalette.DEFAULT));
        int pale=PlasmaPalette.tint(0xfff0e0,0x2080ff);
        assertTrue(((pale>>16)&255)>220);assertEquals(255,pale&255);
    }
    @Test void independentVisualRadiiDoNotChangeTheBaseRadius(){
        var anchor=new SourceAnchor(null,BlockPos.ZERO);
        var look=new ClientLaserApi.Appearance(0x33aaff,1,1,1.4,1.1);
        var frame=new ClientLaserApi.Frame(anchor,Vec3.ZERO,new Vec3(1,0,0),16,.9,true,null,ClientLaserApi.Phase.ACTIVE,1,look);
        assertEquals(.9,frame.radius());assertEquals(.99,frame.visualCoreRadius(),1e-9);assertEquals(1.26,frame.visualOuterRadius(),1e-9);
        var legacy=new ClientLaserApi.Appearance(0x33aaff,.66,1);
        assertEquals(1,legacy.coreRadiusScale());assertEquals(1,legacy.outerRadiusScale());
        assertThrows(IllegalArgumentException.class,()->new ClientLaserApi.Appearance(0xff0000,1,0,Double.NaN,1));
        var large=new ClientLaserApi.Frame(anchor,Vec3.ZERO,new Vec3(1,0,0),16,4,true,null,ClientLaserApi.Phase.ACTIVE,1,look);
        assertEquals(5.6,large.visualOuterRadius(),1e-9);assertEquals(4.4,large.visualCoreRadius(),1e-9);
    }
}
