package dev.sablelightoverhaul;

/** Local visual clock. No world, missile object, collision, or network state. Times are seconds. */
public final class MissileLaunchModel {
    private MissileLaunchModel(){}
    public static final double SHUTDOWN_SECONDS=.15;
    public static double travel(double seconds){return -Math.expm1(-Math.max(0,seconds)*5);}
    public static double radius(double seconds){return .28+.85*(-Math.expm1(-Math.max(0,seconds)*3));}
    public static double opacity(double seconds,double life){
        double x=Math.clamp(seconds/Math.max(.1,life),0,1);
        double fade=Math.clamp((x-.25)/.75,0,1);
        return .60*(1-fade*fade*(3-2*fade));
    }
    public static double flameLength(double diameter,double power){return diameter*(1.5+1.25*Math.clamp(power,0,2));}
    public static double flameWidth(double diameter,double power){return diameter*(.3+.12*Math.clamp(power,0,2));}
    public static int smokeCount(long seed){return 8+Math.floorMod(seed,5);}
    public static final class State {
        private boolean ignited;
        private double power,offAt=Double.NaN;
        /** Returns true once for the first real ignition, even across later power cycles. */
        public boolean update(double now,double output,boolean emitting){
            if(emitting&&output>0){
                boolean first=!ignited;ignited=true;power=output;offAt=Double.NaN;return first;
            }
            if(ignited&&Double.isNaN(offAt))offAt=now;
            return false;
        }
        public void stop(double now){if(Double.isNaN(offAt))offAt=now;}
        public double energy(double now){
            if(Double.isNaN(offAt))return power;
            double t=Math.clamp((now-offAt)/SHUTDOWN_SECONDS,0,1);
            return power*(1-t*t*(3-2*t));
        }
        public boolean finished(double now){return !Double.isNaN(offAt)&&now-offAt>=SHUTDOWN_SECONDS;}
        public boolean ignited(){return ignited;}
    }
}
