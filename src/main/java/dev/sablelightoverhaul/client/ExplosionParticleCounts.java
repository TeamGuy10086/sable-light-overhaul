package dev.sablelightoverhaul.client;

/** A shared quantity curve, independent of visual size and of the MC particle quality setting. */
final class ExplosionParticleCounts {
    static final double FULL_POWER=24;
    static double factor(double power,double minimumFraction){
        double floor=Math.clamp(minimumFraction,.1,1);
        double progress=Math.clamp((power-dev.sablelightoverhaul.BlastPreviewPayload.Impact.MIN_POWER)
            /(FULL_POWER-dev.sablelightoverhaul.BlastPreviewPayload.Impact.MIN_POWER),0,1);
        return floor+(1-floor)*progress;
    }
}
