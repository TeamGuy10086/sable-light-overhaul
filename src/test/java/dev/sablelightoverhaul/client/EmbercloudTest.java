package dev.sablelightoverhaul.client;

import java.util.ArrayList;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EmbercloudTest {
    private static AirEffect event(AirEffect.Form form, double geometry, double sparks) {
        return new AirEffect(form, 4, new Vec3(4,0,0), new Vec3(0,-1,0),
                new Vec3(0,1,0), new Vec3(0,0,1), 175, geometry, sparks, .38f);
    }

    @Test void budgetsAndGates() {
        int[] boxes={0,42,18,36}, tails={0,0,2,6};
        for (var form : AirEffect.Form.values()) {
            var full=event(form,1,1);
            assertEquals(.38f,full.diameter);
            assertEquals(boxes[form.ordinal()],full.pieces.length);
            assertEquals(tails[form.ordinal()],form.trails);
            assertEquals(form.sparks,full.sparks.length);
            assertEquals(0,event(form,0,1).pieces.length);
            assertEquals(0,event(form,1,0).sparks.length);
            assertArrayEquals(full.pieces,event(form,1,0).pieces);
        }
        for(var piece:event(AirEffect.Form.HULL,1,1).pieces) assertTrue(piece.v().y>0);
    }

    @Test void nearbySmokeOnlyMergesAfterFlash() {
        var group=new SmokeGroups();
        var list=new ArrayList<Embercloud.Burst>();
        for(int i=0;i<16;i++) list.add(new Embercloud.Burst(Vec3.ZERO,0,4,i));
        group.plan(list,1,.5);
        assertEquals(1f,group.weight[1]);
        group.plan(list,75,.5);
        assertEquals(0f,group.weight[1]);
        group.plan(list,75,1);
        assertEquals(1f,group.weight[1]);
    }
}
