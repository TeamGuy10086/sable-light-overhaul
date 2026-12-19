package dev.sablelightoverhaul.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import static org.lwjgl.opengl.GL32C.*;

/** Event-local radial profiles, RGBA = local ground, connectivity, reserved and detour in blocks. */
final class TitanGround {
    static final int SPOKES=256, RINGS=128, STEP=8;
    private final float[] data=new float[SPOKES*RINGS*4];
    private final Vec3 center;
    private int ring=1;
    private boolean dirty=true;
    private int tick=Integer.MIN_VALUE;
    TitanGround(Vec3 center){
        this.center=center;
        // The shock is circular. Only the slower basal cloud takes detours.
        for(int i=0;i<data.length;i+=4){data[i+1]=1;data[i+2]=1;}
    }
    // A depression extends only the local skirt. It never lowers the
    // propagation datum, so the far lip cannot shadow an entire spoke.
    static float skirt(float sample){
        if(Float.isNaN(sample))return 0;
        return sample>.75f?Float.NaN:Math.min(0,sample);
    }
    private double channel(Vec3 point,int component){
        double a=Math.atan2(point.z,point.x)*SPOKES/(2*Math.PI)+SPOKES;
        double radial=Math.min(point.horizontalDistance()/STEP,RINGS-1.001);
        int i=(int)a,j=(int)radial;
        int left=4*(j*SPOKES+i%SPOKES)+component,right=4*(j*SPOKES+(i+1)%SPOKES)+component;
        double x=a-i,y=radial-j;
        int row=4*SPOKES;
        return (1.-y)*((1.-x)*data[left]+x*data[right])
            +y*((1.-x)*data[left+row]+x*data[right+row]);
    }
    double waveRange(Vec3 point){
        return point.horizontalDistance();
    }
    double shock(Vec3 point,double t,double travel){
        return channel(point,1)*TitanTiming.impulse(t,travel,point.y-channel(point,0));
    }
    double dustAt(double t,Vec3 point){
        return TitanTiming.dust(t,point.horizontalDistance()+channel(point,3),waveRange(point),point.y,
            channel(point,0),channel(point,1));
    }

    // Read every cell, including those behind a ridge. An open but unreached
    // cell may receive dust from either neighbour. Rock never relays it.
    static void spread(float[] cells,int ring){
        int row=4*ring*SPOKES;
        float arc=(float)(ring*STEP*2*Math.PI/SPOKES);
        for(int sign=-1;sign<=1;sign+=2){
            // A second turn crosses the 0/2pi seam, even after a long wall.
            for(int n=0;n<2*SPOKES;n++){
                int a=Math.floorMod(n*sign,SPOKES);
                int i=row+4*a,j=row+4*Math.floorMod(a-sign,SPOKES);
                if(cells[i+1]==0 || cells[j+1]==0 || !Float.isFinite(cells[j+3]))continue;
                float cost=cells[j+3]+arc*1.15f;
                if(cost<cells[i+3])cells[i+3]=cost;
            }
        }
        for(int a=0;a<SPOKES;a++){
            int i=row+4*a;
            if(!Float.isFinite(cells[i+3])){
                cells[i+1]=0;
                cells[i+3]=0;
            }
        }
    }
    void update(ClientLevel level,int now){
        if(now==tick || ring==RINGS)return;
        tick=now;
        // Complete each ring before its successor. No chunk loading or client tickets.
        int stop=Math.min(RINGS,ring+(ring<12?3:2));
        try(var lod=new VoxyAccess.TitanColumns(level)){
            for(;ring<stop;ring++){
                for(int a=0;a<SPOKES;a++){
                    int i=4*(ring*SPOKES+a), prev=i-4*SPOKES;
                    float y=data[prev];

                    double angle=a*(2*Math.PI/SPOKES);
                    int x=(int)Math.floor(center.x+Math.cos(angle)*ring*STEP);
                    int z=(int)Math.floor(center.z+Math.sin(angle)*ring*STEP);
                    float sample;
                    var chunk=level.getChunkSource().getChunk(x>>4,z>>4,
                            net.minecraft.world.level.chunk.status.ChunkStatus.FULL,false);
                    if(chunk!=null){
                        int h=1+chunk.getHeight(Heightmap.Types.MOTION_BLOCKING,x&15,z&15);
                        sample=h<=level.getMinBuildHeight()?Float.NaN:(float)(h-center.y);
                    }else{
                        double ref=center.y;
                        float h=lod.floor(x,(int)Math.floor(ref),z);
                        // A mip-2 voxel stores four vertical blocks. Treat its containing
                        // cell as level ground when the precise top is unknown.
                        sample=h-ref<4 && h>=ref?0:(float)(h-center.y);
                    }
                    float next=Float.isNaN(sample)?y:skirt(sample);
                    data[i]=Float.isNaN(next)?y:next;
                    data[i+1]=Float.isNaN(next)?0:1;
                    data[i+3]=data[prev+1]>0?data[prev+3]:Float.POSITIVE_INFINITY;
                }
                spread(data,ring);
            }
        }
        dirty=true;
    }
    void bind(int texture,int program){
        glActiveTexture(GL_TEXTURE2);
        glBindTexture(GL_TEXTURE_2D,texture);
        if(dirty){
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA32F,SPOKES,RINGS,0,GL_RGBA,GL_FLOAT,data);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_REPEAT);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
            dirty=false;
        }
        glUniform1i(glGetUniformLocation(program,"titanTerrain"),2);
        glActiveTexture(GL_TEXTURE0);
    }
}
