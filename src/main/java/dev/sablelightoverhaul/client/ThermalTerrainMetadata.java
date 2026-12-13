package dev.sablelightoverhaul.client;

/** Build-time metadata, never a per-frame heat-block scan. Low Sodium material bits remain untouched. */
public final class ThermalTerrainMetadata {
    private static final ThreadLocal<Integer> HEAT=ThreadLocal.withInitial(()->0);
    private ThermalTerrainMetadata(){}
    public static int current(){return HEAT.get();}
    public static int enter(int heat){int previous=current();HEAT.set(Math.clamp(heat,0,15));return previous;}
    public static void restore(int previous){HEAT.set(previous);}
    public static int pack(int material){
        // Only verified Sodium 0.8.12 layout: bits 0..2 are mip/alpha; leave bit 3 reserved.
        if((material&0xf0)!=0)return material;
        return material|(current()<<4);
    }
}
