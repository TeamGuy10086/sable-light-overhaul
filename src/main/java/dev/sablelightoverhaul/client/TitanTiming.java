package dev.sablelightoverhaul.client;

/** Seconds on the local visual clock. No game time or weather writes. */
final class TitanTiming {
    private TitanTiming(){}
    static double ramp(double x){
        x=Math.clamp(x,0.,1.);
        return x*x*(3.-2.*x);
    }
    static boolean onScreen(double x,double y,double w){
        return w>0. && Math.abs(x)<=w && Math.abs(y)<=w;
    }
    static final double FLASH_SCALE=1.30, FLOW_RATE=1.30;
    static final double WINDOW=.8*FLASH_SCALE;
    static final class Exposure {
        private double release=Double.NEGATIVE_INFINITY;
        void reset(){release=Double.NEGATIVE_INFINITY;}
        double sample(double t,boolean visible){
            if(t<0)return 0;
            if(visible && t<WINDOW)release=Double.POSITIVE_INFINITY;
            else if(release==Double.POSITIVE_INFINITY)release=Math.min(t,WINDOW);
            return 1.-ramp((t-release)/WINDOW);
        }
    }
    static double flashGain(double t){
        return .80*ramp((t/FLASH_SCALE-.30)/.22);
    }
    static double coverage(double white,double x,double y){
        double edge=Math.sqrt(1.-(1.-x*x)*(1.-y*y));
        return ramp((white-.48*edge)/.52);
    }
    static final double INITIAL=170., FINAL=85., REACH=1000.;
    static final double DECEL=(INITIAL*INITIAL-FINAL*FINAL)/(2.*REACH);
    static double arrival(double r){
        return 2.*r/(INITIAL+Math.sqrt(Math.max(FINAL*FINAL,INITIAL*INITIAL-2.*DECEL*r)));
    }
    static double impulse(double t,double radius,double elevation){
        double u=t-arrival(radius);
        if(u<=0 || u>=1.25)return 0;
        return ramp(u/.046)*Math.exp(-3.7*u)*(1-ramp((u-.82)/.43))
            *(1-ramp((radius-760)/240))*(1-ramp((Math.abs(elevation)-38)/110));
    }
    static double crestHeight(double wave){
        double h=60.-.005*Math.min(wave,400.)-58./600.*Math.max(0.,wave-400.);
        return Math.max(0.,h)*(1.5-.5*ramp((wave-750.)/250.));
    }
    static double wakeHeight(double wave,double u){
        double halfLife=3.*(1.9+4.1*ramp(wave/REACH));
        return .5*crestHeight(wave)*(.18+.82*Math.pow(.5,Math.max(0.,u-1.)/halfLife));
    }
    static double maxWakeSeconds(double wave){
        return (6.+3.4*ramp(wave/REACH))/1.30*1.175*1.5;
    }
    // Smooth envelope of titan.frag's wake and three basal tiers. Ignore
    // individual noise cells so that the camera never follows marching jitter.
    static double dust(double t,double r,double y,double floor,double support){
        return dust(t,r,r,y,floor,support);
    }
    static double dust(double t,double r,double wave,double y,double floor,double support){
        double u=t-arrival(wave);
        y-=floor;
        if(u<=0 || t>=98 || wave>=REACH || support<=0)return 0;
        double life=maxWakeSeconds(wave);
        double blanket=wakeHeight(wave,u);
        double wake=(1.-ramp((u/life-.13)/.87))*ramp((y+5.)/5.)
            *ramp((blanket*1.08-Math.max(0.,y))/(.36*blanket)) * ramp((1000.-wave)/10.);
        double radius=2.412*(98.+172.*ramp((t-2.)/23.)+36.*ramp((t-25.)/30.));
        double v=r/(radius*.87), erosion=ramp((t-90.)/8.);
        double profile=ramp((t-2.)/10.);
        double top=profile*(1.-.68*erosion)*(71.-24.*ramp((v-.45)/.09)-23.*ramp((v-.73)/.08));
        double foot=ramp((1.-v)/.10)*ramp((y+5.)/5.)*ramp((top+2.-y)/6.)
            *ramp(profile/.16)*(1.-ramp((erosion-.50)/.50));
        return support*ramp(u/.48)*ramp((t-.44)/.28)*Math.max(wake,foot);
    }
    static double cloudRadius(double t){
        if(t<=0.)return 0.;
        // Photon feathers the low deck from 75% of the supplied radius.
        // Only the launch speed is shared with the decelerating ground front.
        double clear=Math.min(2250.,120.+INITIAL*t);
        return clear/.75*(1.-ramp((t-57.)/49.));
    }
    static double height(double t){
        double u=Math.max(0.,t-.045);
        double plume=12.+300.*(1-Math.exp(-.065*u-.405*(1-Math.exp(-.48*u))))+Math.max(0.,t-25.)*.62;
        double ball=3.+21.*(1.-Math.exp(-22.*t))+34.*t;
        return ball+(plume-ball)*ramp((t-.44)/.28);
    }
    static double energy(double t){
        t/=FLASH_SCALE;
        return ramp(t/.035)*(36.*Math.exp(-4.*t)+30.*Math.exp(-1.3*t)+8.)*(1.-ramp((t-2.)/13.));
    }
}
