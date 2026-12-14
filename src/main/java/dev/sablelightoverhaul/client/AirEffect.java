package dev.sablelightoverhaul.client;

import java.util.Random;
import net.minecraft.world.phys.Vec3;

/** Client-side event. Velocity is in blocks per second, direction points into the hit. */
public final class AirEffect {
    public enum Form {
        AIR(0,38,0,3.67), HULL(0,370,0,4.2), INTERCEPT(4,85,3,3.85), BREAKUP(36,265,8,4.55), GROUND(8,0,8,0);
        final int boxes,sparks,trails;
        final double radius;
        Form(int b,int s,int t,double r){boxes=b;sparks=s;trails=t;radius=r;}
    }
    record Piece(Vec3 v,Vec3 spin,Vec3 omega,float tint,double delay,double life) {}
    record Spark(Vec3 v,double delay,double life,float width) {}
    final Form form;
    final Vec3 normal;
    final Piece[] pieces;
    final float[] wakeSizes;
    static int blockCount(int destroyed,int limit,Random rng) {
        int count=0;
        for(int i=0;i<destroyed && count<limit;i++) count+=1+rng.nextInt(4);
        return Math.min(count,limit);
    }

    float fragmentSize(int i,float setting) {
        float size=diameter*setting;
        return switch(form) {
            case INTERCEPT -> Math.min(.22f, size*.38f);
            case AIR,HULL -> Math.min(.29f, size*.43f);
            case GROUND -> Math.min(.48f, size);
            case BREAKUP -> Math.min(.65f, size)*wakeSizes[i];
        };
    }

    final EmberFragment[] bodies;
    final Spark[] sparks;
    final double scale;
    final long seed;
    final float diameter;

    private static Vec3 random(Random r){
        return new Vec3(r.nextGaussian(),r.nextGaussian(),r.nextGaussian());
    }
    static Vec3 at(Vec3 v,double t,double drag){
        double travel=-Math.expm1(-t*drag)/drag;
        return v.scale(travel).add(0,-9*(t-travel)/drag,0);
    }
    private static Vec3 plane(Vec3 p,Vec3 n){return p.subtract(n.scale(n.dot(p)));}
    private Vec3 scatter(Random rng,Vec3 drift,Vec3 bias,boolean spark){
        Vec3 p=random(rng);
        p=p.subtract(normal.scale(.25*p.dot(normal)));
        if(form==Form.HULL)
            p=plane(p,normal).add(normal.scale(.8+1.3*rng.nextDouble())).add(bias.scale(1.8));
        else if(form!=Form.AIR)p=p.add(bias.scale(spark?.9:.62)).add(normal.scale(.17));
        p=p.normalize().scale((6+(spark?23:15)*rng.nextDouble())*scale).add(drift.scale(spark?.34:.77));
        if(form==Form.HULL)p=p.add(normal.scale(Math.max(.4-p.dot(normal),0)));
        return p;
    }
    private static final double[] SAMPLE_TIMES={.05,.72,1.42};
    private Vec3 trail(Random r,Vec3 drift,Vec3 bias,Vec3 view,int index){
        Vec3 preferred=drift.add(bias.scale(9));
        Vec3 best=Vec3.ZERO;
        double high=-Double.MAX_VALUE;
        for(int j=0;j<192;j++){
            Vec3 v=random(r).normalize().scale((12+8*r.nextDouble())*scale).add(preferred).add(normal.scale(1.7));
            Vec3 flat=plane(v,view);
            double speed=flat.length()/scale;
            double score=r.nextDouble()+.56*v.normalize().dot(preferred.normalize())
                -.26*Math.max(0,13-speed)-.16*Math.max(0,speed-23)-.16*Math.max(0,Math.abs(v.y/scale-3)-11);
            for(int k=0;k<index;k++){
                Vec3 prev=pieces[k].v;
                double cosine=v.normalize().dot(prev.normalize());
                score-=15*Math.max(0,flat.normalize().dot(plane(prev,view).normalize())-.75);
                score-=5*Math.max(0,cosine-.82);
                if(form==Form.INTERCEPT){
                    score-=20*Math.max(0,-.35-cosine);
                    for(double t:SAMPLE_TIMES){
                        double c=plane(at(v,t,.92),view).normalize().dot(plane(at(prev,t,.92),view).normalize());
                        score-=24*(Math.max(0,-.46-c)+Math.max(0,c-.65));
                    }
                    score-=.75*Math.max(0,3-Math.abs(speed-plane(prev,view).length()/scale));
                }
            }
            if(form==Form.INTERCEPT){
                Vec3 arc=plane(at(v,.82,.92),view);
                score-=.55*Math.max(0,8*scale-arc.length())+.32*Math.max(0,Math.abs(arc.y)-9*scale);
                score-=.04*Math.abs(v.dot(view));
            }
            if(score>high){best=v;high=score;}
        }
        return best;
    }
    AirEffect(Form form,float power,Vec3 velocity,Vec3 incoming,Vec3 outward,Vec3 view,long seed, double fragments, double sparkScale, float diameter){
        this(form,power,velocity,incoming,outward,view,seed,fragments,sparkScale,diameter,0,0);
    }
    AirEffect(Form form,float power,Vec3 velocity,Vec3 incoming,Vec3 outward,Vec3 view,long seed,
              double fragments,double sparkScale,float diameter,int destroyed,int limit){
        this.diameter=diameter;
        this.form=form;
        this.seed=seed;
        scale=Math.sqrt(Math.clamp(power,1,form==Form.GROUND?32:12)/4.);
        Vec3 direction=incoming.normalize();
        normal=outward.lengthSqr()<1.e-7?direction.scale(-1):outward.normalize();
        Vec3 drift=velocity.scale(1/(1+velocity.length()/36));
        Vec3 bias=plane(direction,normal);
        Random r=new Random(seed);
        double ratio=Math.clamp(fragments,0.,1.);
        int count=switch(form) {
            case AIR,HULL -> (int)Math.round(blockCount(destroyed,limit,r)*ratio);
            case GROUND -> (int)Math.round((4+r.nextInt(5))*ratio);
            case INTERCEPT -> ratio==0 ? 0 : Math.max(form.trails,(int)Math.round(18*.20*ratio));
            case BREAKUP -> ratio==0 ? 0 : Math.max(form.trails,(int)Math.round(form.boxes*ratio));
        };
        pieces=new Piece[count];
        wakeSizes=new float[count];
        double yaw=r.nextDouble()*Math.PI*2;
        int first=r.nextInt(8), second=(first+1+r.nextInt(7))%8;
        bodies=new EmberFragment[pieces.length];
        sparks=new Spark[(int)Math.ceil(form.sparks*Math.clamp(sparkScale,0.,1.))];
        for(int i=0;i<pieces.length;i++){
            Vec3 v;
            wakeSizes[i]=1;
            if(form==Form.GROUND) {
                double az=yaw+2*Math.PI*(i+.72*r.nextDouble())/count;
                double lift=Math.toRadians(24+49*r.nextDouble());
                v=new Vec3(Math.cos(az)*Math.cos(lift),Math.sin(lift),Math.sin(az)*Math.cos(lift))
                        .scale((13+8*r.nextDouble())*scale);
                wakeSizes[i]=.62f+.35f*r.nextFloat();
            } else {
                v=i<form.trails?trail(r,drift,bias,view.normalize(),i):scatter(r,drift,bias,false);
                if(form==Form.BREAKUP && i<form.trails)
                    wakeSizes[i]=i==first || i==second ? 1.35f+.35f*r.nextFloat() : .46f+.77f*r.nextFloat();
            }
            pieces[i]=new Piece(v,random(r).scale(2),random(r).scale(5),
                .18f+r.nextFloat()*.36f,r.nextDouble()*.065,.6+.4*r.nextDouble());
        }
        for(int i=0;i<sparks.length;i++)
            sparks[i]=new Spark(scatter(r,drift,bias,true),r.nextDouble()*.18,.25+r.nextDouble()*.88,.028f+.051f*r.nextFloat());
    }
}
