package dev.sablelightoverhaul;

/** Deterministic thinning after the existing count/budget calculation; consumes no random samples. */
public final class GeometryFragmentScale {
    private GeometryFragmentScale() {}
    public static int count(int original,double scale){
        if(original<0||!Double.isFinite(scale)||scale<0||scale>1)throw new IllegalArgumentException("geometry count scale");
        return Math.min(original,(int)Math.round(original*scale));
    }
    /** Retain the first (large) fragment, then spread the remaining retained samples over the burst.
     * Callers still consume geometry-parameter draws for omitted pieces; provider random draws are separate.
     */
    public static boolean keep(int index,int original,int kept){
        if(kept<=0)return false;
        if(kept>=original||index==0)return true;
        return (long)index*(kept-1)/(original-1)!=(long)(index-1)*(kept-1)/(original-1);
    }
}
