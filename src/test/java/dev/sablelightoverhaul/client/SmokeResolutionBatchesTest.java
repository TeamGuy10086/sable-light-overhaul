package dev.sablelightoverhaul.client;

import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SmokeResolutionBatchesTest {
    @Test void keepsSixteenthMainSmokeAndEighthSurfaceDustInDepthOrder() {
        var batches=SmokeResolutionBatches.split(16,new int[]{16,16,8,8,16});
        assertEquals(java.util.List.of(new SmokeResolutionBatches.Batch(0,2,16),
            new SmokeResolutionBatches.Batch(2,4,8),new SmokeResolutionBatches.Batch(4,5,16)),batches);
    }
    @Test void fullQualityAndIntermediateSettingsOverrideSurfaceFloor() {
        for(int requested:new int[]{1,2,4,8}){
            var batches=SmokeResolutionBatches.split(requested,new int[]{16,8,16,8});
            assertEquals(java.util.List.of(new SmokeResolutionBatches.Batch(0,4,requested)),batches);
        }
    }
    @Test void heavyInterleavingIsBoundedWithoutLosingOrReorderingSmokeOrViolatingFloors() {
        int[] limits=new int[10001];for(int i=0;i<limits.length;i++)limits[i]=i%2==0?16:8;
        var batches=SmokeResolutionBatches.split(16,limits);assertTrue(batches.size()<=8);
        int next=0;
        for(var batch:batches){assertEquals(next,batch.from());assertTrue(batch.to()>batch.from());
            for(int i=batch.from();i<batch.to();i++)assertTrue(batch.divisor()<=limits[i]);
            next=batch.to();
        }
        assertEquals(limits.length,next);
    }
    @Test void unlimitedCloudsRemainOnePassAndEmptyFramesDoNothing() {
        int[] limits=new int[8192];Arrays.fill(limits,16);
        assertEquals(java.util.List.of(new SmokeResolutionBatches.Batch(0,8192,16)),SmokeResolutionBatches.split(16,limits));
        assertTrue(SmokeResolutionBatches.split(16,new int[0]).isEmpty());
    }
}
