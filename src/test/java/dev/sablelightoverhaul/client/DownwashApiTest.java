package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.api.ClientDownwashApi;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DownwashApiTest {
    @Test void optionalStyleDoesNotReplaceRotorGeometry(){
        var f=new ClientDownwashApi.Frame(Vec3.ZERO,new Vec3(0,-1,0),12,2,true,new ClientDownwashApi.Profile(2.5,2.5));
        assertEquals(12,f.diameter());assertEquals(2,f.power());assertEquals(2.5,f.profile().rangeScale());
        assertNull(new ClientDownwashApi.Frame(Vec3.ZERO,new Vec3(0,-1,0),12,2,true).profile());
        assertThrows(IllegalArgumentException.class,()->new ClientDownwashApi.Profile(Double.NaN,1));
    }
    @Test void worldDirectionIsNormalizedAndRotorDiameterIsNotARadius(){
        var frame=new ClientDownwashApi.Frame(new Vec3(1,20,3),new Vec3(0,-4,0),12,1,true);
        assertEquals(new Vec3(0,-1,0),frame.direction());assertEquals(12,frame.diameter());
        assertThrows(IllegalArgumentException.class,()->new ClientDownwashApi.Frame(Vec3.ZERO,Vec3.ZERO,6,1,true));
        assertThrows(IllegalArgumentException.class,()->new ClientDownwashApi.Frame(Vec3.ZERO,new Vec3(1e300,-1,0),6,1,true));
        assertThrows(IllegalArgumentException.class,()->new ClientDownwashApi.Frame(Vec3.ZERO,new Vec3(0,-1,0),Double.NaN,1,true));
        assertThrows(IllegalArgumentException.class,()->new ClientDownwashApi.Frame(Vec3.ZERO,new Vec3(0,-1,0),6,3,true));
    }
}
