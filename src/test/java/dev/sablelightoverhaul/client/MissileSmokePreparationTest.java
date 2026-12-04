package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.MissileSmokePath;
import dev.sablelightoverhaul.MissileSmokePath.Node;
import java.util.List;
import java.util.concurrent.Executors;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MissileSmokePreparationTest {
    @Test
    void preparedHistoryCanBeReusedWhileTheLiveEndpointChanges() throws Exception {
        Node tail = new Node(Vec3.ZERO, 0, 0, 1);
        Node middle = new Node(new Vec3(2, 0, 0), 1, 2, 1);
        Node nextStrip = new Node(new Vec3(40, 3, 0), 2, 40, 2);
        var nodes = List.of(tail, middle, nextStrip);
        var style = new MissileSmokePreparation.Style(.45, .6, 160, .06, 0);
        try (var worker = Executors.newSingleThreadExecutor()) {
            var trail = worker.submit(() ->
                MissileSmokePreparation.prepare(List.of(new MissileSmokePreparation.Input(7, nodes, style)), 20))
                .get().get(7L);
            var geometry = trail.geometry().get(middle);
            assertEquals(new Vec3(1, 0, 0), geometry.tangent());
            assertSame(nextStrip, geometry.after());
            assertEquals(MissileSmokePath.radius(19, .45, .6), geometry.radiusAt(20), 1e-9);
            assertEquals(MissileSmokePath.opacity(20, 160), geometry.opacityAt(21), 1e-9);
            assertFalse(geometry.covers(21.1));

            Node live = new Node(new Vec3(2, 2, 0), 20, 4, 1);
            assertNull(trail.geometry().get(live));
            assertEquals(new Vec3(1, 1, 0).normalize(), MissileSmokePreparation.tangent(middle, tail, live));
            assertEquals(nodes, trail.nodes());
        }
    }
}
