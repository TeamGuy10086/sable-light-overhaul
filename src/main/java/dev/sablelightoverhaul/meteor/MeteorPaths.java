package dev.sablelightoverhaul.meteor;
import java.util.SplittableRandom;
import static java.lang.Math.*;

/** One bounded trajectory table per shower. Times are animation seconds. */
public final class MeteorPaths {
    public static final int N=961;
    private static final double DT=.125;
    public final float[] data=new float[N*16],starts=new float[4],ends=new float[4];
    private record V(double x,double y,double z){
        V add(V b){return new V(x+b.x,y+b.y,z+b.z);}
        V mul(double a){return new V(x*a,y*a,z*a);}
        double dot(V b){return x*b.x+y*b.y+z*b.z;}
        double len(){return sqrt(dot(this));}
        V unit(){return mul(1/len());}
    }
    private record Plan(double radius,double x,double y,double bend,double life,double drag){}
    private final Plan[] plans={
        new Plan(1,0,0,0,0,0),
        new Plan(.185,.80907267,-.58770862,51.565576,21.104627,.046942508),
        new Plan(.106,-.9957221,-.09239861,40.631033,15.419105,.058445023),
        new Plan(.073,-.99793432,-.06424241,35.271688,13.332284,.057164316)};
    public MeteorPaths(long seed){
        starts[1]=62.375f;starts[2]=58.125f;starts[3]=68.375f;
        if(seed!=204){
            var r=new SplittableRandom(seed);
            starts[2]=r.nextInt(456,473)/8f;
            starts[1]=starts[2]+r.nextInt(24,38)/8f;
            starts[3]=starts[1]+r.nextInt(40,55)/8f;
            for(int i=1;i<4;i++){
                double phi=toRadians(r.nextDouble(-6,49));
                plans[i]=new Plan(plans[i].radius,(r.nextBoolean()?1:-1)*cos(phi),-sin(phi),
                    r.nextDouble(56-10*i,67-8*i),23-3*i+r.nextDouble(-1,1),r.nextDouble(.044,.071));
            }
        }
        // Shift only the first blue split after scheduling the other two.
        starts[2]-=3f;
        V v=new V(-.106,-.29,1).mul(.030);
        trace(0,new V(.425,.683,0).add(v.mul(-35)),v);
    }
    private void trace(int lane,V p,V v){
        Plan part=plans[lane];
        double radius=part.radius;
        V axis=v.unit(),side=new V(part.x,part.y,0);
        V normal=lane==0?side:side.add(axis.mul(-side.dot(axis))).unit();
        for(int j=(int)(starts[lane]*8);j<N;j++){
            double t=j*DT;
            if(lane==0)for(int i=1;i<4;i++)if(t==starts[i]){
                trace(i,p,v);
                radius=cbrt(pow(radius,3)-pow(plans[i].radius,3));
            }
            double u=lane==0?0:(t-starts[lane])/part.life;
            double density=exp((.45-max(p.y,0))/.112), rel=v.len()/.0314,heat=density*rel*rel*rel;
            double fade=min(1,(1-u)/.33);
            double lum=1.6*(1-exp(-1.75*pow(heat,.48)))*pow(radius,.72)*fade*fade*(3-2*fade);
            int k=4*(lane*N+j);
            boolean alive=u<1&&radius>.004&&p.y>0;
            data[k]=(float)p.x;data[k+1]=(float)p.y;data[k+2]=(float)p.z;
            if(!alive)continue;
            data[k+3]=(float)lum;ends[lane]=(float)t;
            double drag=.00028*density*rel/radius;
            if(lane==0)v=v.mul(1-DT*drag).add(new V(0,-DT*.000011,0));
            else{
                double w=min(1,(u+.5*DT/part.life)/.89);
                double theta=toRadians(part.bend)*w*w*(3-2*w);
                v=axis.mul(cos(theta)).add(normal.mul(sin(theta))).mul(v.len()*exp(-(part.drag+.035*u+drag)*DT));
            }
            p=p.add(v.mul(DT));
            radius=max(0,radius-DT*.0041*heat);
        }
    }
}
