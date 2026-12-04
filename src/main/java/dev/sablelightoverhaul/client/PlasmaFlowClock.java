package dev.sablelightoverhaul.client;

/** Client monotonic tick integration; changing speed preserves phase continuity. */
final class PlasmaFlowClock {
    private double last=Double.NaN,phase;
    double sample(double tick,double speed){
        if(Double.isNaN(last)){last=tick;phase=tick;}
        else{phase+=Math.clamp(tick-last,0,5)*speed;last=Math.max(last,tick);}
        return phase;
    }
}
