package dev.sablelightoverhaul.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExplosionParticleCountsTest {
    @Test void defaultCurveStartsAtSixAndCapsAtTwentyFour() {
        assertEquals(.6,ExplosionParticleCounts.factor(6,.6),1e-12);
        assertEquals(.8,ExplosionParticleCounts.factor(15,.6),1e-12);
        assertEquals(1,ExplosionParticleCounts.factor(24,.6),1e-12);
        assertEquals(1,ExplosionParticleCounts.factor(96,.6),1e-12);
        assertEquals(.6,ExplosionParticleCounts.factor(1,.6),1e-12);
    }
    @Test void oneDisablesReductionAndTenPercentIsAllowed() {
        for(int power=0;power<100;power++)assertEquals(1,ExplosionParticleCounts.factor(power,1));
        assertEquals(.1,ExplosionParticleCounts.factor(6,.1),1e-12);
        assertEquals(.55,ExplosionParticleCounts.factor(15,.1),1e-12);
    }
    @Test void allCountCategoriesRemainMonotonicAndNeverExceedExistingCounts() {
        for(double quality:new double[]{1,.65,.35})for(int configured:new int[]{0,1,4,5,8,9,14,96}){
            int previous=0;
            for(int power=6;power<=48;power++){
                int actual=(int)Math.ceil(configured*quality*ExplosionParticleCounts.factor(power,.6));
                assertTrue(actual>=previous);assertTrue(actual<=Math.ceil(configured*quality));previous=actual;
                if(configured==0)assertEquals(0,actual);
            }
        }
    }
}
