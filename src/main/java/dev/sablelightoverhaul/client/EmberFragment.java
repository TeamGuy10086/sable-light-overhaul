package dev.sablelightoverhaul.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** One clock for the mesh, block sweep and historical smoke samples. */
final class EmberFragment {
    final Vec3 origin, velocity;
    final AirEffect.Piece piece;
    final int tick, epoch;
    final boolean sweep, burning;
    final float size;
    boolean batched;
    double stopped=Double.POSITIVE_INFINITY;
    private double tested;

    EmberFragment(Vec3 origin,AirEffect.Piece piece,int tick,boolean burning,boolean sweep,float size,double speed) {
        this.origin=origin;
        this.piece=piece;
        this.tick=tick;
        this.burning=burning;
        this.sweep=sweep;
        this.velocity=piece.v().scale(speed);
        this.size=size;
        this.epoch=ClientFlashes.visualEpoch();
    }

    Vec3 position(double seconds) { return origin.add(AirEffect.at(velocity,seconds,.92)); }

    boolean expired(int now) {
        return epoch!=ClientFlashes.visualEpoch() || !ClientFlashes.effectsEnabled()
            || !ImpactExplosionConfig.enabled.get() || !ImpactExplosionConfig.embercloud.get()
            || now-tick>=100 || now<tick || (now-tick)/20.-piece.delay()>=stopped;
    }

    void advance(ClientLevel level,int now) {
        if(!sweep || Double.isFinite(stopped) || now<tick)return;
        // Check the interval about to be rendered. Each segment is visited at most once.
        double end=(now-tick+1)/20.-piece.delay();
        while(tested<end) {
            double to=Math.min(end,tested+.05);
            Vec3 a=position(tested), b=position(to);
            var hit=level.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,
                    net.minecraft.world.phys.shapes.CollisionContext.empty()));
            if(hit.getType()!=HitResult.Type.MISS) {
                stopped=tested+(to-tested)*Math.min(1,a.distanceTo(hit.getLocation())/Math.max(1.e-9,a.distanceTo(b)));
                return;
            }
            tested=to;
        }
    }
}
