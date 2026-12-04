package dev.sablelightoverhaul.client;

import java.util.ArrayList;
import java.util.List;

/** Contiguous sorted ranges preserve smoke order while honoring per-smoke resolution floors. */
final class SmokeResolutionBatches {
    record Batch(int from,int to,int divisor) {}
    static List<Batch> split(int requested,int[] limits) {
        var batches=new ArrayList<Batch>();
        for(int i=0;i<limits.length;i++){
            int divisor=Math.min(requested,limits[i]);
            if(!batches.isEmpty() && batches.getLast().divisor()==divisor){
                var last=batches.removeLast();batches.add(new Batch(last.from(),i+1,divisor));
            }else batches.add(new Batch(i,i+1,divisor));
        }
        // Alternating dust/cloud depths must not turn into one framebuffer pass per particle.
        // Linear fallback to at most eight ranges, merging towards finer quality, never below a floor.
        if(batches.size()>8){
            batches.clear();
            for(int from=0;from<limits.length;){
                int to=Math.min(limits.length,from+(limits.length+7)/8),divisor=requested;
                for(int i=from;i<to;i++)divisor=Math.min(divisor,limits[i]);
                batches.add(new Batch(from,to,divisor));from=to;
            }
        }
        return batches;
    }
}
