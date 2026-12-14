package dev.sablelightoverhaul.client;

// Time is measured in fractional game ticks. The spatial noise coordinates,
// strata and ray budget stay fixed throughout the transition.
final class DetailRamp {
    private double last=Double.NaN, previous, strength;
    private static double smooth(double x){return x*x*(3-2*x);}

    float update(double now,double blend,double q){
        double dt=now-last;
        if(q>=.85 || !(dt>=-2 && dt<10)){
            last=now;
            previous=blend;
            strength=0;
            return 1;
        }
        if(dt>0){
            // Ramp down over the first quarter of the three-tick transition.
            double distance=Math.abs(blend-previous);
            if(distance>1e-7)
                strength=Math.min(1,strength+4*distance);
            else
                strength=Math.max(0,strength-dt/(5.-2.*q));
            last=now;
            previous=blend;
        }
        return (float)(1-(.72-.48*q)*smooth(strength));
    }
}
