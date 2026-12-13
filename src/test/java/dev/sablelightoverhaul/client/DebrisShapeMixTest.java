package dev.sablelightoverhaul.client;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DebrisShapeMixTest {
    @Test void exactDistributionIsSeventyFivePercentCubesAndFifteenPercentBricks() {
        int[] counts=new int[8];
        for(int i=0;i<100;i++)counts[DebrisShapeMix.model(i)]++;
        assertArrayEquals(new int[]{75,15,2,2,2,1,1,2},counts);
    }
    @Test void threeCubeSizesHaveEqualWeightsAndAccentsKeepTheirScale() {
        int[] sizes=new int[3];
        for(int i=0;i<75;i++) {
            float s=DebrisShapeMix.scale(i);
            if(s==.55f)sizes[0]++;else if(s==.8f)sizes[1]++;else {assertEquals(1f,s);sizes[2]++;}
        }
        assertArrayEquals(new int[]{25,25,25},sizes);
        for(int i=75;i<100;i++)assertEquals(1f,DebrisShapeMix.scale(i));
    }
    @Test void invalidRandomSamplesAreRejected() {
        for(int i:new int[]{-1,100,Integer.MAX_VALUE}) {
            assertThrows(IllegalArgumentException.class,()->DebrisShapeMix.model(i));
            assertThrows(IllegalArgumentException.class,()->DebrisShapeMix.scale(i));
        }
    }
}
