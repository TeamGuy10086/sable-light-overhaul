package dev.sablelightoverhaul;

import dev.sablelightoverhaul.api.EffectApi;
import dev.sablelightoverhaul.api.ServerExplosionVisualApi;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExplosionVisualStylesTest {
    private static Explosion bareExplosion() throws Exception {
        var field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return (Explosion)((sun.misc.Unsafe)field.get(null)).allocateInstance(Explosion.class);
    }
    private static EffectApi.ImpactEvent event(float power) {
        return new EffectApi.ImpactEvent(null, Vec3.ZERO, Vec3.ZERO, power, .2f,
            new float[]{6, 12}, 4, EffectApi.HitClass.GROUND, 1, null, null, null, null);
    }
    @Test void instanceBindingIsConsumedOnceAndCannotLeakToAnotherExplosion() throws Exception {
        Explosion a=bareExplosion(), b=bareExplosion();
        assertTrue(ServerExplosionVisualApi.override(a,5,1.3,.7));
        assertNull(ExplosionVisualStyles.take(b));
        var style=ExplosionVisualStyles.take(a);
        assertEquals(new ExplosionVisualStyles.Style(5,1.3,.7),style);
        assertNull(ExplosionVisualStyles.take(a));
    }
    @Test void nestedVisualDispatchRestoresScopeEvenWhenListenerThrows() {
        var a=event(6);var b=event(12);
        assertEquals(6,ExplosionVisualStyles.visualPower(a));
        ExplosionVisualStyles.dispatch(a,new ExplosionVisualStyles.Style(5,1.3,.7),()->{
            assertEquals(5,ExplosionVisualStyles.visualPower(a));
            assertEquals(12,ExplosionVisualStyles.visualPower(b));
            assertEquals(6,a.yield());
            assertArrayEquals(new float[]{5,10},ExplosionVisualStyles.visualReach(a));
            assertArrayEquals(new float[]{6,12},a.reach());
            assertThrows(IllegalStateException.class,()->ExplosionVisualStyles.dispatch(b,
                new ExplosionVisualStyles.Style(3,1,1),()->{throw new IllegalStateException();}));
            assertEquals(5,ExplosionVisualStyles.visualPower(a));
        });
        assertEquals(6,ExplosionVisualStyles.visualPower(a));
    }
    @Test void capabilitiesSelectExactlyOnePacketAndPreserveUnmarkedPath() {
        for(boolean styled:new boolean[]{false,true})for(boolean legacy:new boolean[]{false,true}) {
            assertEquals(styled?2:legacy?1:0,StyledImpactPayload.delivery(true,styled,legacy));
            assertEquals(legacy?1:0,StyledImpactPayload.delivery(false,styled,legacy));
        }
    }
    @Test void malformedStyleCannotEnterServerBindings() {
        for(float power:new float[]{0,-1,49,Float.NaN,Float.POSITIVE_INFINITY})
            assertThrows(IllegalArgumentException.class,()->new ExplosionVisualStyles.Style(power,1,.7));
        for(double scale:new double[]{0,-1,Double.NaN,Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class,()->new ExplosionVisualStyles.Style(5,scale,.7));
            assertThrows(IllegalArgumentException.class,()->new ExplosionVisualStyles.Style(5,1.3,scale));
        }
        assertThrows(IllegalArgumentException.class,()->ServerExplosionVisualApi.override(null,5,1.3,.7));
    }
}
