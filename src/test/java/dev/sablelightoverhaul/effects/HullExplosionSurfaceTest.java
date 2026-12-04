package dev.sablelightoverhaul.effects;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HullExplosionSurfaceTest {
    @Test void emptyAirAndTerrainWithoutHullContactStayUnclassified() {
        assertNull(HullExplosionSurface.closestNormal(Vec3.ZERO, end -> null));
    }
    @Test void nearbyRotatedHullKeepsItsWorldNormal() {
        var center = new Vec3(-920,80,26);
        var normal = new Vec3(1,1,0).normalize();
        assertEquals(normal,HullExplosionSurface.closestNormal(center,
            end -> new HullExplosionSurface.Contact(center.add(.1,.1,0),normal)));
    }
    @Test void distantBodyDoesNotConvertAirburstToHull() {
        assertNull(HullExplosionSurface.closestNormal(Vec3.ZERO,
            end -> new HullExplosionSurface.Contact(new Vec3(0,2,0),new Vec3(0,1,0))));
    }
    @Test void closestActualSurfaceWinsOverAnotherBody() {
        var normal = new Vec3(0,1,0);
        assertEquals(normal,HullExplosionSurface.closestNormal(Vec3.ZERO,
            end -> end.y>0 ? new HullExplosionSurface.Contact(new Vec3(0,.1,0),normal)
                : new HullExplosionSurface.Contact(new Vec3(.5,0,0),new Vec3(1,0,0))));
    }
}
