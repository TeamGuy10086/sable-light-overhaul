package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import static org.lwjgl.opengl.GL32C.*;

class CloudPass implements Embercloud.Renderer {
    private int cloud, gainLoc;
    private final DetailRamp ramp=new DetailRamp();
    float gain=1;
    float amplitude(double now,double q){return ramp.update(now,screen.blend,q);}
    private final int normal, dense, economy, compose;

    private final SmokeGroups groups=new SmokeGroups();
    private final float[] weights=new float[Embercloud.MAX_BURSTS];
    private boolean crowded;
    final SmokeScreen screen=new SmokeScreen();
    private final int crop, prefilter;
    private final int corners=glGenTextures(), cornerFbo=glGenFramebuffers();
    private int cornerWidth,cornerHeight;

    // Filter across rows before upsampling so the cost scales with the volume grid.
    private void filterCorners(double q){
        glDisable(GL_BLEND);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,cornerFbo);
        glActiveTexture(GL_TEXTURE1);
        glBindTexture(GL_TEXTURE_2D,corners);
        if(width!=cornerWidth || height!=cornerHeight){
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA16F,width+1,height+1,0,GL_RGBA,GL_FLOAT,0L);
            linear(GL_TEXTURE_2D);
            glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,corners,0);
            if(glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)
                throw new IllegalStateException("Incomplete corner framebuffer");
            cornerWidth=width;
            cornerHeight=height;
        }
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D,layer);
        glViewport(0,0,activeWidth+1,activeHeight+1);
        glUseProgram(prefilter);
        glUniform1i(glGetUniformLocation(prefilter,"layer"),0);
        glUniform1f(glGetUniformLocation(prefilter,"quality"),(float)q);
        glUniform4f(glGetUniformLocation(prefilter,"rect"),left,bottom,activeWidth,activeHeight);
        glDrawArrays(GL_TRIANGLES,0,3);
        glEnable(GL_BLEND);
    }
    int activeWidth,activeHeight;
    private int left,bottom;

    // Centre the active rectangle within the preallocated texture.
    private void viewport(double q){
        double t=screen.blend;
        double ease=t*t*(3-2*t);
        double scale=.62+.38*q*q;
        activeWidth=width-(int)Math.round((width-Math.ceil(width*scale))*ease);
        activeHeight=height-(int)Math.round((height-Math.ceil(height*scale))*ease);
        left=(width-activeWidth)/2;
        bottom=(height-activeHeight)/2;
    }

    CloudPass() { this("cloud.frag"); }
    CloudPass(boolean airborne){this("cloud.frag",true,"crop.frag","prefilter.frag",airborne);}
    private final AirDraw air;

    private final int lobeProgram, tableFbo, table;
    private final int tableParamsLoc;
    private int countLoc, centersLoc, paramsLoc;
    private void select(int id) {
        if (cloud==id) return;
        cloud=id;
        gainLoc=glGetUniformLocation(id,"jitterGain");
        countLoc=glGetUniformLocation(id,"burstCount");
        centersLoc=glGetUniformLocation(id,"spheres[0]");
        paramsLoc=glGetUniformLocation(id,"timesSeeds[0]");
    }
    private final float[] centers=new float[Embercloud.MAX_BURSTS*4];
    private final float[] params=new float[Embercloud.MAX_BURSTS*2];

    CloudPass(String fragment) { this(fragment,fragment.equals("cloud.frag"),"crop.frag","prefilter.frag"); }

    CloudPass(String fragment, boolean supportsDense, String reconstruction, String filter) {
        this(fragment,supportsDense,reconstruction,filter,false);
    }
    private CloudPass(String fragment,boolean supportsDense,String reconstruction,String filter,boolean airborne){
        String flags=airborne?"#define AIR\n":"";
        air=airborne?new AirDraw():null;
        crop=program(reconstruction);
        prefilter=program(filter);
        compose=program("screen.vert","compose.frag",fragment.equals("titan.frag")?"#define TITAN":"");
        normal=program("screen.vert",fragment,flags);
        dense=supportsDense ? program("screen.vert",fragment,flags+"#define DENSE") : 0;
        economy=dense!=0 ? program("screen.vert",fragment,flags+"#define DENSE\n#define ECONOMY") : 0;
        select(normal);
        // Old single-burst shaders remain usable in the comparison harness.
        lobeProgram=countLoc<0 ? 0 : program("screen.vert","lobes.frag",flags);
        tableParamsLoc=countLoc<0 ? -1 : glGetUniformLocation(lobeProgram,"timesSeeds[0]");
        tableFbo=countLoc<0 ? 0 : glGenFramebuffers();
        table=countLoc<0 ? 0 : glGenTextures();
    }
    static final class MissingTarget extends RuntimeException {}
    private final int colorOnly = glGenFramebuffers();
    private final int vao = glGenVertexArrays(), fbo = glGenFramebuffers();
    private final int layer = glGenTextures(), field = glGenTextures();
    private int width, height;
    private boolean loaded;

    private static byte[] resource(String path) {
        try (var in = Objects.requireNonNull(CloudPass.class.getResourceAsStream("/assets/sablelightoverhaul/embercloud/"+path))) {
            return in.readAllBytes();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static int program(String fragment) {
        return program("screen.vert",fragment,"");
    }

    static int program(String vertex, String fragment, String defines) {
        int program = glCreateProgram();
        for (String file : List.of(vertex, fragment)) {
            int shader = glCreateShader(file.endsWith(".vert") ? GL_VERTEX_SHADER : GL_FRAGMENT_SHADER);
            String source=new String(resource(file), StandardCharsets.UTF_8);
            if (!defines.isEmpty() && file.equals(fragment))
                source=source.replace("#version 150","#version 150\n"+defines);
            glShaderSource(shader, source);
            glCompileShader(shader);
            if (glGetShaderi(shader, GL_COMPILE_STATUS)==0)
                throw new IllegalStateException(file+" "+glGetShaderInfoLog(shader));
            glAttachShader(program, shader);
            glDeleteShader(shader);
        }
        glBindFragDataLocation(program,0,"color");
        glBindFragDataLocation(program,1,"surface");
        glLinkProgram(program);
        if (glGetProgrami(program, GL_LINK_STATUS)==0)
            throw new IllegalStateException(glGetProgramInfoLog(program));
        return program;
    }

    private static void linear(int target) {
        glTexParameteri(target,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
        glTexParameteri(target,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
    }

    private void prepare(int w, int h) {
        glActiveTexture(GL_TEXTURE1);
        glBindTexture(GL_TEXTURE_3D,field);
        if (!loaded) {
            byte[] bytes = resource("noise.bin");
            if (bytes.length != 64*64*64) throw new IllegalStateException("Invalid noise volume");
            glTexImage3D(GL_TEXTURE_3D,0,GL_R8,64,64,64,0,GL_RED,GL_UNSIGNED_BYTE,
                         BufferUtils.createByteBuffer(bytes.length).put(bytes).flip());
            linear(GL_TEXTURE_3D);
            if (table!=0) {
                glActiveTexture(GL_TEXTURE2);
                glBindTexture(GL_TEXTURE_2D,table);
                glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA32F,16,Embercloud.MAX_BURSTS,0,GL_RGBA,GL_FLOAT,0L);
                glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);
                glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
                glBindFramebuffer(GL_DRAW_FRAMEBUFFER,tableFbo);
                glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,table,0);
                if (glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)
                    throw new IllegalStateException("Incomplete lobe framebuffer");
            }
            loaded = true;
        }
        glActiveTexture(GL_TEXTURE0);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,fbo);
        if (w != width || h != height) {
            glBindTexture(GL_TEXTURE_2D,layer);
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA16F,w,h,0,GL_RGBA,GL_FLOAT,0L);
            linear(GL_TEXTURE_2D);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
            glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,layer,0);
            if (glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)
                throw new IllegalStateException("Incomplete cloud framebuffer");
            width=w;
            height=h;
        }
    }

    private static void enable(int flag, boolean on) {
        if (on) glEnable(flag); else glDisable(flag);
    }

    private static void uniforms(int id, Vec3 pos, float age, Embercloud.Burst burst) {
        glUniform3f(glGetUniformLocation(id,"center"),(float)pos.x,(float)pos.y,(float)pos.z);
        glUniform1f(glGetUniformLocation(id,"age"),age);
        glUniform1f(glGetUniformLocation(id,"radius"),burst.radius());
        glUniform1f(glGetUniformLocation(id,"seed"),burst.seed());
    }

    private final float[] lighting = new float[Embercloud.MAX_BURSTS * 18];

    private void batch(List<Embercloud.Burst> bursts, Vec3 eye, double now, double q) {
        groups.plan(bursts,now,q);
        int count=0;
        for(int j=0;j<bursts.size();j++){
            if(groups.weight[j]<=0)continue;
            var b=bursts.get(j);
            int i=count++;
            if(air!=null)air.row(i,b.air());
            weights[i]=groups.weight[j]*groups.absorption[j];
            centers[4*i]=(float)(b.pos().x-eye.x);
            centers[4*i+1]=(float)(b.pos().y-eye.y);
            centers[4*i+2]=(float)(b.pos().z-eye.z);
            centers[4*i+3]=b.radius()*groups.expansion[j];
            params[2*i]=Math.max(.001f,(float)(now-b.start())/20);
            params[2*i+1]=b.seed();
            EmberLighting.volume(b.pos(),b.radius(),lighting,i);
        }
        // Each texel holds one animated lobe's center and inverse squared radius.
        glDisable(GL_BLEND);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,tableFbo);
        glViewport(0,0,16,count);
        glUseProgram(lobeProgram);
        if(air!=null)air.upload(lobeProgram);
        glUniform2fv(tableParamsLoc,params);
        glDrawArrays(GL_TRIANGLES,0,3);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,fbo);
        glViewport(left,bottom,activeWidth,activeHeight);
        glActiveTexture(GL_TEXTURE2);
        glBindTexture(GL_TEXTURE_2D,table);
        glActiveTexture(GL_TEXTURE0);
        glUseProgram(cloud);
        glUniform1i(glGetUniformLocation(cloud,"lobeTable"),2);
        if(air!=null)air.upload(cloud);
        glUniform3fv(glGetUniformLocation(cloud,"irradiance[0]"), lighting);
        glUniform1i(glGetUniformLocation(cloud,"thermal"), ThermalVision.enabled() ? 1 : 0);
        glUniform2f(glGetUniformLocation(cloud,"opacity"), ImpactExplosionConfig.fireOpacity.get().floatValue(),
                ImpactExplosionConfig.smokeCount.get() == 0 ? 0 : ImpactExplosionConfig.smokeOpacity.get().floatValue());
        glUniform1i(countLoc,count);
        if(crowded){
            if(gainLoc>=0)glUniform1f(gainLoc,gain);
            glUniform1fv(glGetUniformLocation(cloud,"weights[0]"),weights);
            glUniform1f(glGetUniformLocation(cloud,"quality"),(float)q);
        }
        glUniform4fv(centersLoc,centers);
        glUniform2fv(paramsLoc,params);
        glDrawArrays(GL_TRIANGLES,0,3);
        glEnable(GL_BLEND);
    }

    void draw(int hdr, RenderTarget target, Matrix4f inverse, List<Embercloud.Burst> bursts, Vec3 eye, double now) {
        draw(hdr,target,inverse,bursts,eye,now,.5);
    }

    @Override public void draw(int hdr, RenderTarget target, Matrix4f inverse, List<Embercloud.Burst> bursts, Vec3 eye, double now, double quality) {
        render(hdr,target,inverse,bursts,eye,now,quality,null);
    }

    void drawTitan(int hdr,RenderTarget target,TitanPreview.Frame frame){
        render(hdr,target,frame.inverse(),List.of(),frame.eye(),0,1,frame);
    }

    private void render(int hdr, RenderTarget target, Matrix4f inverse, List<Embercloud.Burst> bursts,
                        Vec3 eye,double now,double quality,TitanPreview.Frame titan){
        // Raw GL is confined to this block. Restore bindings without changing Minecraft's state cache.
        int previous=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING), program=glGetInteger(GL_CURRENT_PROGRAM);
        int array=glGetInteger(GL_VERTEX_ARRAY_BINDING), unit=glGetInteger(GL_ACTIVE_TEXTURE);
        int[] viewport=new int[4];
        glGetIntegerv(GL_VIEWPORT,viewport);
        boolean cull=glIsEnabled(GL_CULL_FACE);
        boolean blend=glIsEnabled(GL_BLEND), depth=glIsEnabled(GL_DEPTH_TEST), scissor=glIsEnabled(GL_SCISSOR_TEST);
        int src=glGetInteger(GL_BLEND_SRC_RGB), dst=glGetInteger(GL_BLEND_DST_RGB);
        int srcA=glGetInteger(GL_BLEND_SRC_ALPHA), dstA=glGetInteger(GL_BLEND_DST_ALPHA);
        int eq=glGetInteger(GL_BLEND_EQUATION_RGB), eqA=glGetInteger(GL_BLEND_EQUATION_ALPHA);
        glActiveTexture(GL_TEXTURE0);
        int tex=glGetInteger(GL_TEXTURE_BINDING_2D);
        glActiveTexture(GL_TEXTURE1);
        int previousCorners=glGetInteger(GL_TEXTURE_BINDING_2D);
        int noise=glGetInteger(GL_TEXTURE_BINDING_3D);
        glActiveTexture(GL_TEXTURE2);
        int previousTable=glGetInteger(GL_TEXTURE_BINDING_2D);
        glActiveTexture(GL_TEXTURE3);
        int previousSurface=glGetInteger(GL_TEXTURE_BINDING_2D);
        try {
            // Keep a fading cluster on the coarse grid until the final wisps.
            int count=bursts.size();
            double q=Math.clamp(quality,0.,1.);
            int threshold=2+(int)Math.round(8*q);
            crowded=dense!=0 && q<1 && (count>=threshold || (count>=2 && crowded
                    && bursts.stream().allMatch(b -> now-b.start()>65)));
            if(!crowded) q=1;
            select(q>=.85?normal:q<.28?economy:dense);
            // Pixel cost grows quadratically. Spend resolution later than sample quality.
            double fraction=q<=.5 ? (1.+q)/6. : .25+(q-.5)*(q-.5);
            prepare((int)Math.ceil(target.width*fraction),(int)Math.ceil(target.height*fraction));
            if(titan!=null){
                left=bottom=0;
                activeWidth=width;
                activeHeight=height;
            }else{
                screen.update(inverse,bursts,eye,now,q);
                gain=amplitude(now,q);
                viewport(q);
            }
            glDisable(GL_SCISSOR_TEST);
            glDisable(GL_CULL_FACE);
            glDisable(GL_DEPTH_TEST);
            glEnable(GL_BLEND);
            glBlendEquation(GL_FUNC_ADD);
            glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA);
            if (hdr!=0) {
                glBindFramebuffer(GL_DRAW_FRAMEBUFFER,colorOnly);
                glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,hdr,0);
                glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_TEXTURE_2D,target.getDepthTextureId(),0);
                if (glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE) throw new MissingTarget();
            }
            if(air!=null)air.begin(hdr==0?target.frameBufferId:colorOnly,target,inverse,bursts,eye,now,q,width,height,fbo);
            // HDR validation above leaves the scene bound. Only clear/march into our own layer.
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,fbo);
            glBindVertexArray(vao);
            glViewport(left,bottom,activeWidth,activeHeight);
            if(countLoc<0)glClearBufferfv(GL_COLOR,0,new float[4]);
            glBindTexture(GL_TEXTURE_2D,target.getDepthTextureId());
            float[] matrix=inverse.get(new float[16]);
            glUseProgram(cloud);
            // Photon applies exposure after this pass. Scale only the emitted energy.
            int daylight=glGetUniformLocation(cloud,"hdrDay");
            if(daylight>=0){
                var level=net.minecraft.client.Minecraft.getInstance().level;
                float sky=hdr==0 || level==null ? 0 : level.getSkyDarken(1f);
                glUniform1f(daylight,Math.clamp((sky-.25f)/.75f,0f,1f));
            }
            glUniform1i(glGetUniformLocation(cloud,"field"),1);
            glUniform1i(glGetUniformLocation(cloud,"scene"),0);
            glUniformMatrix4fv(glGetUniformLocation(cloud,"inverseVP"),false,matrix);
            if(titan!=null){
                titan.upload(cloud,corners);
                glDrawArrays(GL_TRIANGLES,0,3);
            }else if (countLoc>=0) batch(bursts,eye,now,q);
            else for (var burst : bursts) {
                Vec3 p=burst.pos().subtract(eye);
                float age=Math.max(.001f,(float)(now-burst.start())/20);
                uniforms(cloud,p,age,burst);
                glDrawArrays(GL_TRIANGLES,0,3);
            }
            if(air!=null){
                air.trails(left,bottom,activeWidth,activeHeight);
                glBindVertexArray(vao);
            }
            boolean filtered=crowded && q<.85;
            if(filtered)filterCorners(q);
            // The reconstruction shader reads world depth. Never sample an attachment
            // of the active draw FBO, even with depth writes disabled.
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,colorOnly);
            glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,hdr==0?target.getColorTextureId():hdr,0);
            if(hdr!=0)glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_TEXTURE_2D,0,0);
            if (glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)
                throw new IllegalStateException("Incomplete Embercloud composition target");
            glViewport(0,0,target.width,target.height);
            boolean cropped=filtered || activeWidth!=width || activeHeight!=height;
            int compose=cropped?crop:this.compose;
            glUseProgram(compose);
            glUniform1i(glGetUniformLocation(compose,"hasSurface"),air!=null?1:0);
            glUniform1i(glGetUniformLocation(compose,"volumeDepth"),3);
            if(air!=null) {
                glActiveTexture(GL_TEXTURE3);
                glBindTexture(GL_TEXTURE_2D,air.surface);
                glActiveTexture(GL_TEXTURE0);
            }
            glUniformMatrix4fv(glGetUniformLocation(compose,"inverseVP"),false,matrix);
            glUniform1i(glGetUniformLocation(compose,"hdr"),hdr!=0?1:0);
            if(cropped){
                glUniform4f(glGetUniformLocation(compose,"rect"),left,bottom,activeWidth,activeHeight);
                glUniform1i(glGetUniformLocation(compose,"filtered"),filtered?1:0);
                glUniform1i(glGetUniformLocation(compose,"corners"),1);
            }
            glUniform1i(glGetUniformLocation(compose,"coarse"),titan!=null || crowded?1:0);
            glUniform1i(glGetUniformLocation(compose,"thermal"),ThermalVision.enabled()?1:0);
            if(titan!=null || crowded || cropped){
                glActiveTexture(GL_TEXTURE2);
                glBindTexture(GL_TEXTURE_2D,target.getDepthTextureId());
                glActiveTexture(GL_TEXTURE0);
            }
            glUniform1i(glGetUniformLocation(compose,"fullDepth"),titan!=null || crowded || cropped?2:0);
            glBindTexture(GL_TEXTURE_2D,layer);
            glUniform1i(glGetUniformLocation(compose,"layer"),0);
            glDrawArrays(GL_TRIANGLES,0,3);
        } finally {
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,colorOnly);
            glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,0,0);
            if(hdr!=0)glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_TEXTURE_2D,0,0);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,previous);
            glViewport(viewport[0],viewport[1],viewport[2],viewport[3]);
            glUseProgram(program);
            glBindVertexArray(array);
            glActiveTexture(GL_TEXTURE3);
            glBindTexture(GL_TEXTURE_2D,previousSurface);
            glActiveTexture(GL_TEXTURE2);
            glBindTexture(GL_TEXTURE_2D,previousTable);
            glActiveTexture(GL_TEXTURE1);
            glBindTexture(GL_TEXTURE_3D,noise);
            glBindTexture(GL_TEXTURE_2D,previousCorners);
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D,tex);
            glActiveTexture(unit);
            glBlendFuncSeparate(src,dst,srcA,dstA);
            glBlendEquationSeparate(eq,eqA);
            enable(GL_CULL_FACE,cull);
            enable(GL_BLEND,blend);
            enable(GL_DEPTH_TEST,depth);
            enable(GL_SCISSOR_TEST,scissor);
        }
    }
}
