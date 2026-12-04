package dev.sablelightoverhaul;

import dev.sablelightoverhaul.effects.BlockHitDispatch;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ImpactDirectionTest {
    @Test void hitsReverseWorldIncidenceAndRicochetsReflectAcrossWorldNormal() {
        Vec3 incoming=new Vec3(3,-4,0), normal=new Vec3(0,1,0);
        assertTrue(new Vec3(-3,4,0).distanceTo(BlockHitDispatch.sprayDirection(incoming,normal,false))<1e-8);
        assertEquals(new Vec3(3,4,0),BlockHitDispatch.sprayDirection(incoming,normal,true));
        Vec3 rotatedIncoming=new Vec3(4,3,0),rotatedNormal=new Vec3(-1,0,0);
        assertEquals(new Vec3(-4,3,0),BlockHitDispatch.sprayDirection(rotatedIncoming,rotatedNormal,true));
    }
}
