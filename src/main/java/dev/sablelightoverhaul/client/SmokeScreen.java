package dev.sablelightoverhaul.client;

import java.util.Arrays;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

// Projected union of smoke footprints. This estimates work, not post-depth opacity.
class SmokeScreen {
    private final int[] rows=new int[18];
    private final Matrix4f vp=new Matrix4f();
    private final Vector4f clip=new Vector4f();
    double area, blend;
    private boolean reduced;
    private double last=Double.NaN;

    void update(Matrix4f inverse,List<Embercloud.Burst> bursts,Vec3 eye,double now,double q){
        double dt=now-last;
        // A small correction of the client clock must not restart a transition.
        // Hold its high-water mark until game time catches up.
        if(dt<0 && dt>=-2 && q<1)return;
        last=now;
        if(q>=1 || !(dt>=0 && dt<10)){
            area=blend=0;
            reduced=false;
            if(q>=1)return;
            dt=0;
        }
        Arrays.fill(rows,0);
        inverse.invert(vp);
        double sx=16*Math.sqrt(vp.m00()*vp.m00()+vp.m10()*vp.m10()+vp.m20()*vp.m20());
        double sy=9*Math.sqrt(vp.m01()*vp.m01()+vp.m11()*vp.m11()+vp.m21()*vp.m21());
        for(var b:bursts){
            double age=(now-b.start())*.05;
            double radius=b.radius()*(.68+.88*Math.clamp(age/2.6,0.,1.))*Math.clamp(5-age,0.,1.);
            Vec3 p=b.pos();
            vp.transform(clip.set((float)(p.x-eye.x),(float)(p.y-eye.y+.54*radius),(float)(p.z-eye.z),1));
            if(clip.w<=-radius || radius<=0)continue;
            double inv=1./Math.max(.01,clip.w);
            double cx=16+16*clip.x*inv, cy=9+9*clip.y*inv;
            double rx=radius*sx*inv, ry=radius*sy*inv;
            for(int y=Math.max(0,(int)(cy-ry));y<18 && y<cy+ry;y++){
                double v=(y+.5-cy)/ry;
                if(Math.abs(v)>=1)continue;
                double dx=rx*Math.sqrt(1-v*v);
                int lo=Math.clamp((int)Math.round(cx-dx),0,32);
                int hi=Math.clamp((int)Math.round(cx+dx),0,32);
                rows[y]|=(int)((1L<<hi)-(1L<<lo));
            }
        }
        int n=0;
        for(int row:rows)n+=Integer.bitCount(row);
        area=n/576.;
        double threshold=.26+.22*q;
        if(area>threshold)reduced=true;
        if(area<threshold*.64)reduced=false;
        blend=Math.clamp(blend+(reduced?1:-1)*Math.min(1,dt/3.),0.,1.);
    }
}
