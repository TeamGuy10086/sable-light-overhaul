package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import java.util.*;
import java.nio.FloatBuffer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import static org.lwjgl.opengl.GL33C.*;

final class AirDraw {
    private static class Batch {
        final int program,vao=glGenVertexArrays(),vbo=glGenBuffers(),stride;
        final FloatBuffer data;
        Batch(String type,int capacity,String names,int... widths){
            program=CloudPass.program("air_"+type+".vert","air_"+type+".frag","");
            stride=Arrays.stream(widths).sum();
            data=BufferUtils.createFloatBuffer(capacity*stride);
            int previous=glGetInteger(GL_VERTEX_ARRAY_BINDING),old=glGetInteger(GL_ARRAY_BUFFER_BINDING);
            glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER,vbo);
            int offset=0,i=0;
            for(String name:names.split(" ")){
                int index=glGetAttribLocation(program,name);
                glEnableVertexAttribArray(index);
                glVertexAttribPointer(index,widths[i],GL_FLOAT,false,4*stride,offset*4L);
                glVertexAttribDivisor(index,1);
                offset+=widths[i++];
            }
            glBindVertexArray(previous);
            glBindBuffer(GL_ARRAY_BUFFER,old);
        }
        void vec(Vec3 p){data.put((float)p.x).put((float)p.y).put((float)p.z);}
        // Write the analytical trail endpoints directly, without allocating per-spark vectors.
        void point(Vec3 center,Vec3 v,double seconds,double speed) {
            double travel=-Math.expm1(-1.48*seconds)/1.48;
            double distance=travel*speed;
            data.put((float)(center.x+v.x*distance));
            data.put((float)(center.y+v.y*distance-9*(seconds-travel)/1.48));
            data.put((float)(center.z+v.z*distance));
        }
        void setup(Matrix4f vp,Vector3f right,Vector3f up){
            glUseProgram(program);
            glUniform1i(glGetUniformLocation(program,"thermal"),ThermalVision.enabled()?1:0);
            glUniformMatrix4fv(glGetUniformLocation(program,"vp"),false,vp.get(new float[16]));
            glUniform3f(glGetUniformLocation(program,"rightDir"),right.x,right.y,right.z);
            glUniform3f(glGetUniformLocation(program,"upDir"),up.x,up.y,up.z);
            data.flip();
            if(data.hasRemaining()){
                int old=glGetInteger(GL_ARRAY_BUFFER_BINDING);
                glBindBuffer(GL_ARRAY_BUFFER,vbo);
                glBufferData(GL_ARRAY_BUFFER,data,GL_STREAM_DRAW);
                glBindBuffer(GL_ARRAY_BUFFER,old);
            }
        }
        void draw(int vertices){
            if(!data.hasRemaining())return;
            glUseProgram(program);
            glBindVertexArray(vao);
            glDrawArraysInstanced(GL_TRIANGLES,0,vertices,data.remaining()/stride);
        }
    }
    final Batch cubes=new Batch("cube",16*96,"center spin tint hot diameter",3,3,3,1,1);
    final Batch sparks=new Batch("spark",16*370,"tail head width energy",3,3,1,1);
    final Batch smoke=new Batch("trail",16*(8*190+256),"center radius weight heat phase lightRgb",3,1,1,1,1,3);
    final float[] info=new float[64];
    final int surface=glGenTextures();
    int w,h;
    record Puff(Vec3 p,float radius,float density,float heat,float phase, float r,float g,float b) {}
    final float[] wake=new float[6];
    final ArrayList<Puff> puffs=new ArrayList<>();
    void column(Vec3 world,Vec3 eye,float radius,float opacity,int tint,int seed,float angle) {
        EmberLighting.sample(world,wake,0);
        // Negative heat encodes rotation for cold dust, separate from trail opacity.
        puffs.add(new Puff(world.subtract(eye),radius,opacity*2.45f,-10-angle%6.284f,seed,
            wake[0]*((tint>>16)&255)/118f,wake[1]*((tint>>8)&255)/118f,wake[2]*(tint&255)/118f));
    }
    void upload(int program){glUniform4fv(glGetUniformLocation(program,"airInfo[0]"),info);}
    void row(int i,AirEffect a){
        int k=i*4;
        info[k+3]=a==null || a.form==AirEffect.Form.GROUND ? 0 :a.form.ordinal()+1;
        if(a!=null){
            info[k]=(float)a.normal.x;info[k+1]=(float)a.normal.y;info[k+2]=(float)a.normal.z;
        }
    }
    void add(AirEffect a,Vec3 world,Vec3 center,double t,double q){
        if(a.form==AirEffect.Form.GROUND && a.bodies.length>0) {
            center=center.add(a.bodies[0].origin.subtract(world));
            world=a.bodies[0].origin;
        }
        for(int i=0;i<a.pieces.length;i++){
            var b=a.pieces[i];
            double age=t-b.delay();
            if(age<0)continue;
            var body=a.bodies[i];
            boolean burning=body.burning;
            boolean visible=age<body.stopped;
            if(!burning && (!visible || body.batched))continue;
            Vec3 velocity=body.velocity;
            Vec3 tip=center.add(AirEffect.at(velocity,age,.92));
            if (visible && !body.batched) {
                double hot=burning?(.32+.6*Math.exp(-age*2))*Math.max(0,1-age/3.4):.24*Math.exp(-age*5);
                cubes.vec(tip);cubes.vec(b.spin().add(b.omega().scale(age)));
                cubes.data.put(b.tint()).put(.98f*b.tint()).put(.92f*b.tint()).put((float)hot).put(body.size);
            }
            if(!burning)continue;
            if (ImpactExplosionConfig.smokeCount.get()==0 || ImpactExplosionConfig.smokeOpacity.get()==0) continue;
            // Limit spacing near fast heads while preserving integrated density.
            double step=Math.clamp(.46*a.scale*a.wakeSizes[i]/Math.max(1.,velocity.length()),.016,.016*(2-q));
            double life=2.95*b.life();
            double early=Math.max(0,age-2.65),late=Math.min(body.stopped,Math.min(life,age));
            if(early>=late)continue;
            EmberLighting.sample(world.add(AirEffect.at(velocity,early,.92)),wake,0);
            EmberLighting.sample(world.add(AirEffect.at(velocity,late,.92)),wake,3);
            for(int j=0;;j++){
                double s=.04+j*step;
                if(s>=late)break;
                double dt=age-s;
                if(dt>2.65)continue;
                double phase=i*3.96+s*4.5,wiggle=Math.sqrt(dt)*.16;
                Vec3 p=center.add(AirEffect.at(velocity,s,.92)).add(
                    dt*(.54+.29*Math.sin(phase*1.32))+wiggle*Math.sin(j*2.73),
                    dt*(.57+.39*Math.cos(phase*1.4))+wiggle*Math.sin(j*3.24+i),
                    dt*.30*Math.cos(1.7*phase)+wiggle*Math.cos(j*2.8));
                double size=(.39+1.18*Math.pow(dt,.7))*(.99+.22*Math.sin(j*.73+i)+.18*Math.cos(j*.28+2*i));
                double f=Math.pow(1-dt/2.65,1.32)*Math.pow(1-s/life,.76);
                float u=(float)((s-early)/(late-early));
                puffs.add(new Puff(p,(float)(size*a.scale*a.wakeSizes[i]),(float)(1.63*f*(.8+.28*Math.sin(j*.35+i))*(step/.016)/(1+dt*2.9)),
                    (float)(1.19*Math.exp(-dt*11)*f),i*3.57f,
                    wake[0]+u*(wake[3]-wake[0]),wake[1]+u*(wake[4]-wake[1]),wake[2]+u*(wake[5]-wake[2])));
            }
            if(visible && age<life)puffs.add(new Puff(tip,(float)(.68*a.scale*a.wakeSizes[i]),1.42f,(float)(1.65*(1-age/life)),i*3.57f,wake[3],wake[4],wake[5]));
        }
        if(t<0 || t>=1.32 || a.sparks.length==0)return;
        float width=ImpactExplosionConfig.sparkWidth.get().floatValue();
        double length=.048*ImpactExplosionConfig.sparkLength.get();
        double speed=ImpactExplosionConfig.sparkSpeed.get();
        for(var s:a.sparks){
            double age=t-s.delay();
            if(age<0 || age>=s.life())continue;
            sparks.point(center,s.v(),Math.max(0,age-length),speed);
            sparks.point(center,s.v(),age,speed);
            sparks.data.put(s.width()*width).put((float)Math.pow(1-age/s.life(),.95));
        }
    }
    void begin(int destination,RenderTarget target,Matrix4f inverse,List<Embercloud.Burst> bursts,Vec3 eye,double now,
               double q,int width,int height,int fbo){
        cubes.data.clear();sparks.data.clear();smoke.data.clear();puffs.clear();
        for(var b:bursts)if(b.air()!=null)add(b.air(),b.pos(),b.pos().subtract(eye),(now-b.start())/20,q);
        if(!ThermalVision.enabled())
            for(var column:Embercloud.columns) column.volumeColumn(this,eye,now-Math.floor(now));
        puffs.sort(Comparator.comparingDouble(p->p.p.lengthSqr()));
        Matrix4f vp=new Matrix4f(inverse).invert();
        Vector3f right=inverse.transformDirection(new Vector3f(1,0,0)).normalize();
        Vector3f up=inverse.transformDirection(new Vector3f(0,1,0)).normalize();
        cubes.setup(vp,right,up);sparks.setup(vp,right,up);
        boolean mask=glGetBoolean(GL_DEPTH_WRITEMASK);
        int func=glGetInteger(GL_DEPTH_FUNC);
        try{
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,destination);
            glViewport(0,0,target.width,target.height);
            glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL);glDepthMask(true);
            glDisable(GL_BLEND);cubes.draw(36);
            glDepthMask(false);glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE);
            sparks.draw(6);
        }finally{
            glDepthMask(mask);glDepthFunc(func);glDisable(GL_DEPTH_TEST);
            glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA);
        }
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,fbo);
        glActiveTexture(GL_TEXTURE2);glBindTexture(GL_TEXTURE_2D,surface);
        if(w!=width || h!=height){
            w=width;h=height;
            glTexImage2D(GL_TEXTURE_2D,0,GL_R32F,w,h,0,GL_RED,GL_FLOAT,0L);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
        }
        glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT1,GL_TEXTURE_2D,surface,0);
        glDrawBuffers(new int[]{GL_COLOR_ATTACHMENT0,GL_COLOR_ATTACHMENT1});
        glActiveTexture(GL_TEXTURE0);
        smoke.setup(vp,right,up);
        int p=smoke.program;
        glUniform1f(glGetUniformLocation(p,"tailAlpha"),ImpactExplosionConfig.debrisTailOpacity.get().floatValue()/.65f);
        glUniform1i(glGetUniformLocation(p,"field"),1);
        glUniform1i(glGetUniformLocation(p,"surface"),2);
        glUniformMatrix4fv(glGetUniformLocation(p,"inverseVP"),false,inverse.get(new float[16]));
        glUniform1f(glGetUniformLocation(p,"clock"),(float)((now%20000)/20));
    }
    void trails(int x,int y,int width,int height){
        glDrawBuffer(GL_COLOR_ATTACHMENT0);
        glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT1,GL_TEXTURE_2D,0,0);
        if(puffs.isEmpty())return;
        glActiveTexture(GL_TEXTURE2);glBindTexture(GL_TEXTURE_2D,surface);glActiveTexture(GL_TEXTURE0);
        int p=smoke.program;
        glUseProgram(p);
        glUniform4f(glGetUniformLocation(p,"viewport"),x,y,width,height);
        // Behind the nearest smoke surface, accumulate front to back. In
        // front of the surface use conventional back-to-front alpha blending.
        for(int side=-1;side<=1;side+=2){
            smoke.data.clear();
            for(var puff:side<0?puffs:puffs.reversed()){
                smoke.vec(puff.p);
                smoke.data.put(puff.radius).put(puff.density).put(puff.heat).put(puff.phase).put(puff.r).put(puff.g).put(puff.b);
            }
            smoke.data.flip();
            int old=glGetInteger(GL_ARRAY_BUFFER_BINDING);
            glBindBuffer(GL_ARRAY_BUFFER,smoke.vbo);
            glBufferData(GL_ARRAY_BUFFER,smoke.data,GL_STREAM_DRAW);
            glBindBuffer(GL_ARRAY_BUFFER,old);
            glUniform1i(glGetUniformLocation(p,"side"),side);
            if(side<0)glBlendFunc(GL_ONE_MINUS_DST_ALPHA,GL_ONE);
            else glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA);
            smoke.draw(6);
        }
    }
}
