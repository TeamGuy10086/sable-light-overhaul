package dev.sablelightoverhaul.client;

/** Stable fractional admission, including exact thirds without burst-to-burst random extremes. */
final class FragmentCollisionAllocation {
    private double remainder;
    boolean next(double fraction) {
        if(fraction<=0)return false;
        if(fraction>=1)return true;
        remainder+=fraction;
        if(remainder+1e-12<1)return false;
        remainder=Math.max(0,remainder-1);
        return true;
    }
}
