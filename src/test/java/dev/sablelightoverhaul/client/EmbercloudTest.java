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

    @Test void preserveLegacyCutoff() {
        for (var form: new AirEffect.Form[]{AirEffect.Form.AIR,AirEffect.Form.HULL,AirEffect.Form.INTERCEPT}) {
            double a=EmberScale.air(15,form), b=EmberScale.air(16,form);
            assertEquals(2 * Math.sqrt(16./15.), b/a, 1.e-6);
            assertTrue(EmberScale.air(12,form)>EmberScale.air(6,form));
        }
        assertEquals(2 * Math.sqrt(16./15.), EmberScale.ground(16)/EmberScale.ground(15), 1.e-6);
        assertTrue(EmberScale.ground(6)>EmberScale.air(6,AirEffect.Form.AIR));
    }

    @Test void seededEjectionAndDrag() {
        for (int seed=0;seed<32;seed++) {
            for(var form:AirEffect.Form.values()) {
                var a=new AirEffect(form,6,new Vec3(3,-2,0),new Vec3(.8,-.2,0),new Vec3(.5,.3,.8),
                    new Vec3(0,0,1),seed,1,1,.38f);
                for(var p:a.pieces) {
                    assertTrue(p.delay()>=0 && p.delay()<=.065);
                    if(form==AirEffect.Form.HULL)assertTrue(p.v().dot(a.normal)>.39);
                    assertTrue(Double.isFinite(AirEffect.at(p.v(),3,.92).length()));
                    assertEquals(0,AirEffect.at(p.v(),0,.92).length(),1.e-7);
                }
                for(var spark:a.sparks){
                    assertTrue(spark.delay()+spark.life()<1.32);
                    assertTrue(spark.width()>0);
                }
                if(form==AirEffect.Form.INTERCEPT) {
                    Vec3 v=a.pieces[0].v(),w=a.pieces[1].v();
                    var x=new Vec3(v.x,v.y,0).normalize();
                    var y=new Vec3(w.x,w.y,0).normalize();
                    assertTrue(Math.abs(x.dot(y))<.96,"overlapping or opposed wakes: "+seed);
                }
            }
        }
    }
}
