package dev.sablelightoverhaul.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FragmentCollisionAllocationTest {
    @Test void defaultThirdsAreEvenAcrossSmallBursts() {
        var quota=new FragmentCollisionAllocation();
        for(int i=0;i<300;i++)assertEquals(i%3==2,quota.next(1.0/3));
    }
    @Test void extremesAreExactAndFractionsNeverCreateAnExcessBudget() {
        for(double fraction:new double[]{0,.01,.25,1.0/3,.7,1}){
            var quota=new FragmentCollisionAllocation();int admitted=0;
            for(int i=1;i<=10000;i++){
                if(quota.next(fraction))admitted++;
                assertTrue(admitted<=Math.ceil(i*fraction));
                assertTrue(i*fraction-admitted<1.000001);
            }
        }
    }
    @Test void changingTheSliderAffectsFutureAdmissions() {
        var quota=new FragmentCollisionAllocation();assertFalse(quota.next(1.0/3));
        for(int i=0;i<10;i++)assertFalse(quota.next(0));
        for(int i=0;i<10;i++)assertTrue(quota.next(1));
    }
}
