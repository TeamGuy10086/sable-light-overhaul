package dev.sablelightoverhaul;

/** Independent low-pressure, short-bore visual envelopes; seconds and world-block units. */
public final class SmoothboreMuzzleModel {
    private SmoothboreMuzzleModel() {}
    public static double travel(double seconds){return -Math.expm1(-Math.max(0,seconds)*7);}
    public static double growth(double seconds){return 1+2.6*(-Math.expm1(-Math.max(0,seconds)*5));}
    public static double alpha(double seconds,double life,boolean center){
        double t=Math.clamp(seconds/Math.max(.1,life),0,1);
        double fade=Math.clamp((t-.35)/.65,0,1);
        return (1-fade*fade*(3-2*fade))*(center?Math.exp(-seconds*7):1);
    }
}
