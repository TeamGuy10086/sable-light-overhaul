package dev.sablelightoverhaul.client;

import java.util.Arrays;
import java.util.List;
import static dev.sablelightoverhaul.client.Embercloud.MAX_BURSTS;

// Group by world position and time, never by camera order. Newer anchors
// outlive their members. Only nearby, similarly sized bursts can share smoke.
final class SmokeGroups {
    final float[] weight=new float[MAX_BURSTS];
    final float[] absorption=new float[MAX_BURSTS];
    final float[] expansion=new float[MAX_BURSTS];
    private final int[] order=new int[MAX_BURSTS], size=new int[MAX_BURSTS];
    private static float smooth(double x){
        x=Math.clamp(x,0.,1.);
        return (float)(x*x*(3-2*x));
    }
    private static int compare(Embercloud.Burst a,Embercloud.Burst b){
        int c=Double.compare(a.start(),b.start());
        return c!=0?c:Float.compare(a.seed(),b.seed());
    }
    void plan(List<Embercloud.Burst> bursts,double now,double q){
        int n=bursts.size();
        Arrays.fill(weight,1f);
        Arrays.fill(expansion,1f);
        Arrays.fill(absorption,1f);
        if(q>=.85 || n<2)return;
        Arrays.fill(size,0);
        for(int i=0;i<n;i++){
            int j=i;
            while(j>0 && compare(bursts.get(order[j-1]),bursts.get(i))<0){
                order[j]=order[j-1];j--;
            }
            order[j]=i;
        }
        // Large groups amortize the cost of a translucent column across
        // nearby bursts. No screen-space history or camera-dependent ranking.
        float reduction=smooth((.8-q)/.48);
        double reach=1.42-1.14*q+.52*reduction;
        int cap=(q<.3?6:3)+Math.round(2*reduction);
        double onset=Math.max(1.25,2.05+1.45*q-.94*reduction);
        for(int k=0;k<n;k++){
            int i=order[k],anchor=-1;
            var b=bursts.get(i);
            if(b.air()!=null && b.air().form!=AirEffect.Form.GROUND)continue;
            double nearest=Double.POSITIVE_INFINITY;
            for(int j=0;j<k;j++){
                int a=order[j];
                var other=bursts.get(a);
                if(size[a]==0 || size[a]>=cap || other.start()-b.start()>14) continue;
                double radius=Math.min(other.radius(),b.radius());
                if(radius<.72*Math.max(other.radius(),b.radius()))continue;
                double d=b.pos().distanceToSqr(other.pos());
                if(d<nearest && d<radius*radius*reach*reach){anchor=a;nearest=d;}
            }
            if(anchor<0){size[i]=1;continue;}
            size[anchor]++;
            double age=(now-b.start())/20.;
            // Let the younger member finish its flash before sharing smoke.
            double anchorAge=(now-bursts.get(anchor).start())/20.;
            float amount=smooth((age-onset)/.83)*smooth((anchorAge-1.15)/.75)*smooth((.85-q)/.2);
            weight[i]=1-amount;
            float transfer=amount*(1-smooth((age-4.1)/.9));
            expansion[anchor]+=transfer*(.065f+.018f*reduction);
            absorption[anchor]+=transfer*.48f*reduction;
        }
    }
}
