package dev.sablelightoverhaul.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TitanSurfaceTest {
    @Test void pitOnlyExtendsLocalSkirt(){
        float[] profile={0,-8,-7,-2,0,-3,0,Float.NaN,0};
        for(float h:profile)assertEquals(Float.isNaN(h)?0f:h,TitanGround.skirt(h));
    }

    @Test void uphillStillBlocksAtSourceDatum(){
        assertEquals(0f,TitanGround.skirt(.75f));
        assertTrue(Float.isNaN(TitanGround.skirt(1)));
    }

    @Test void canyonExitFansOutButCannotCrossASealedRidge(){
        int n=TitanGround.SPOKES, ring=40, first=4*ring*n;
        float[] data=new float[first+4*n];
        for(int a=0;a<n;a++){
            int i=first+4*a;
            data[i+1]=(a==6||a==n-6)?0:1;
            data[i+3]=a==0?0:Float.POSITIVE_INFINITY;
        }
        TitanGround.spread(data,ring);
        for(int a=1;a<=5;a++){
            int i=first+4*a;
            assertEquals(1,data[i+1]);
            assertTrue(data[i+3]>data[i-1]);
            assertEquals(data[i+3],data[first+4*(n-a)+3],1e-4);
        }
        for(int a=6;a<=n-6;a++)assertEquals(0,data[first+4*a+1]);
    }
    @Test void dustUsesHeightAboveValleyFloor(){
        for(double age:new double[]{5.,28.}){
            assertEquals(TitanTiming.dust(age,400,2,0,1),TitanTiming.dust(age,400,-56,-58,1),1e-6);
            assertTrue(TitanTiming.dust(age,400,-56,-58,1)>.5);
            assertEquals(0.,TitanTiming.dust(age,400,10,-58,1));
        }
    }
    @Test void frontIsCircularAtEveryAzimuth(){
        var center=new net.minecraft.world.phys.Vec3(10008.5,121.05,9912.5);
        var a=new TitanGround(center);
        var b=new TitanGround(center);
        double min=Double.MAX_VALUE,max=0;
        for(int i=0;i<=1024;i++){
            double angle=i*Math.PI/512.;
            var v=new net.minecraft.world.phys.Vec3(400.*Math.cos(angle),0,400.*Math.sin(angle));
            double r=a.waveRange(v);
            assertEquals(r,b.waveRange(v));
            assertEquals(400.,r,1e-6);
            min=Math.min(min,r);max=Math.max(max,r);
        }
        assertTrue(max-min<1.e-6);
        assertEquals(a.waveRange(new net.minecraft.world.phys.Vec3(400,0,-1e-7)),
                     a.waveRange(new net.minecraft.world.phys.Vec3(400,0,1e-7)),1e-5);
    }
}
