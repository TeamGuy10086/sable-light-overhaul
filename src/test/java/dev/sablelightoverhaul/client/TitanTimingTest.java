package dev.sablelightoverhaul.client;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TitanTimingTest {
    @Test void whiteoutOnlyDuringOpening(){
        assertTrue(TitanTiming.onScreen(.3,-.1,1));
        assertFalse(TitanTiming.onScreen(0,0,-1));
        assertFalse(TitanTiming.onScreen(0,1.01,1));
        var e=new TitanTiming.Exposure();
        assertEquals(0.,e.sample(1.04,true));
        e.reset();
        assertEquals(0.,e.sample(.5,false));
        assertEquals(1.,e.sample(1.039,true));
        assertEquals(.5,e.sample(1.56,true),1e-6);
        assertEquals(0.,e.sample(2.08,true));
    }
    @Test void turnAwayAndReenter(){
        var e=new TitanTiming.Exposure();
        assertEquals(1.,e.sample(.05,true));
        assertEquals(1.,e.sample(.1,false));
        assertEquals(.5,e.sample(.62,false),1e-6);
        assertEquals(1.,e.sample(.65,true));
        e.sample(.7,false);
        assertEquals(0.,e.sample(1.75,true));
        e.reset();
        assertEquals(0.,e.sample(.4,false));
    }
    @Test void fireballPrecedesLimitedWhite(){
        assertEquals(0.,TitanTiming.flashGain(.39));
        assertEquals(.4,TitanTiming.flashGain(.533),1e-6);
        assertEquals(.8,TitanTiming.flashGain(.677),1e-6);
        for(int i=0;i<160;i++)assertTrue(TitanTiming.flashGain(i*.01)<=.8);
    }
    @Test void ignitionKeepsRising(){
        for(int i=1;i<=72;i++)assertTrue(TitanTiming.height(i*.01)>TitanTiming.height((i-1)*.01));
        assertTrue(TitanTiming.energy(.04)>60);
    }
    @Test void dustFollowsWakeAndBase(){
        assertEquals(0.,TitanTiming.dust(2,400,2,0,1));
        assertTrue(TitanTiming.dust(5,400,2,0,1)>.55);
        assertEquals(0.,TitanTiming.dust(5,400,65,0,1));
        assertEquals(0.,TitanTiming.dust(13.,400,2,0,1));
        assertTrue(TitanTiming.dust(24,400,2,0,1)>.9);
        assertEquals(0.,TitanTiming.dust(24,400,2,0,0));
        assertEquals(0.,TitanTiming.dust(24,400,-5,0,1));
    }
    @Test void allBaseTiersClearTogether(){
        for(int r:new int[]{0,150,400,540}){
            assertEquals(1.,TitanTiming.dust(90,r,2,0,1));
            assertEquals(1.,TitanTiming.dust(94,r,2,0,1));
            assertEquals(TitanTiming.dust(96,0,2,0,1),TitanTiming.dust(96,r,2,0,1),1e-6);
            assertEquals(0.,TitanTiming.dust(98,r,2,0,1));
        }
    }
    @Test void wakeClearsEarlierAndTracksLocalTravel(){
        assertEquals(0.,TitanTiming.dust(3,400,500,2,0,1));
        assertTrue(TitanTiming.dust(4,400,500,2,0,1)>.9);
        assertTrue(TitanTiming.dust(8.4,400,2,0,1)>0.);
        assertEquals(0.,TitanTiming.dust(13.,400,2,0,1));
        assertEquals(0.,TitanTiming.dust(35,690,2,0,1));
    }
    @Test void edgesRecoverFirst(){
        for(int i=0;i<=100;i++){
            double x=i*.01;
            assertEquals(1.,TitanTiming.coverage(1.,x,1.),1e-8);
            assertEquals(0.,TitanTiming.coverage(0.,x,0.));
            assertTrue(TitanTiming.coverage(.5,x,0.)>=TitanTiming.coverage(.5,x,1.));
        }
        assertTrue(TitanTiming.coverage(.5,0,0)>.98);
        assertTrue(TitanTiming.coverage(.5,0,1)<.02);
        assertTrue(TitanTiming.height(.3)>25);
    }
    @Test void raisedCrestTapersOnlyInFinalQuarter(){
        assertEquals(90.,TitanTiming.crestHeight(0.),1e-6);
        assertEquals(87.,TitanTiming.crestHeight(400.),1e-6);
        assertEquals(1.5*58.*250./600.,TitanTiming.crestHeight(750.),1e-6);
        assertEquals(1.25*58.*125./600.,TitanTiming.crestHeight(875.),1e-6);
        assertEquals(0.,TitanTiming.crestHeight(1000.),1e-6);
    }
    @Test void settlingClockRunsAtOneThirdSpeed(){
        assertEquals(45.,TitanTiming.wakeHeight(0.,1.),1e-6);
        assertEquals(45.*(.18+.82*.5),TitanTiming.wakeHeight(0.,1.+3.*1.9),1e-6);
        assertTrue(TitanTiming.dust(18.,900.,2.,0.,1.)>0.);
        assertEquals(0.,TitanTiming.dust(21.,900.,2.,0.,1.));
    }
    @Test void localWakeLifetimeExtendsByHalf(){
        for(double r:new double[]{0.,400.,750.,900.,1000.}){
            double q=r/1000.;
            double old=(6.+3.4*q*q*(3.-2.*q))/1.30*1.175;
            assertEquals(old*1.5,TitanTiming.maxWakeSeconds(r),1e-8);
        }
    }
    @Test void slowedFront(){
        assertEquals(1000./127.5,TitanTiming.arrival(1000),1e-6);
        assertEquals(85.,170.-TitanTiming.DECEL*TitanTiming.arrival(1000),1e-6);
        assertEquals(0.,TitanTiming.impulse(1.82,400,0));
        assertTrue(TitanTiming.impulse(TitanTiming.arrival(400)+.07,400,0)>.5);
    }
    @Test void followsWave(){
        for(int i=0;i<=1000;i+=10){
            double t=TitanTiming.arrival(i);
            assertEquals(i,t*(170.-5.41875*t),1e-5);
            assertEquals(0.,TitanTiming.impulse(t-.01,i,0));
            assertEquals(0.,TitanTiming.impulse(t+1.3,i,0));
        }
        assertTrue(TitanTiming.impulse(TitanTiming.arrival(620)+.07,620,0)>.5);
        assertEquals(0.,TitanTiming.impulse(TitanTiming.arrival(620)+.07,620,150));
    }
    @Test void lightAndOpeningReset(){
        assertEquals(0.,TitanTiming.energy(0));
        assertTrue(TitanTiming.energy(.1)>30);
        assertTrue(TitanTiming.energy(15)>0.);
        assertEquals(0.,TitanTiming.energy(19.5));
        assertEquals(0.,TitanTiming.cloudRadius(0));
        assertEquals(120.,TitanTiming.cloudRadius(.000001)*.75,.001);
        for(int i=1;i<=120;i++){
            double t=i*.1;
            assertEquals(120.+170.*t,TitanTiming.cloudRadius(t)*.75,1e-6);
        }
        assertEquals(2250.,TitanTiming.cloudRadius(13)*.75,1e-6);
        assertEquals(2250.,TitanTiming.cloudRadius(57)*.75,1e-6);
        assertEquals(1125.,TitanTiming.cloudRadius(81.5)*.75,1e-6);
        assertEquals(0.,TitanTiming.cloudRadius(106));
        assertTrue(TitanTiming.height(5)>135);
    }
}
