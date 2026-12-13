package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.meteor.*;
import dev.sablelightoverhaul.api.ClientThermalApi;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import org.joml.Matrix3f;
import static org.lwjgl.opengl.GL33.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

@EventBusSubscriber(modid="sablelightoverhaul",value=Dist.CLIENT)
public final class MeteorSky {
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private static MeteorEvent playback;
    private static float speed, rainSpeed;
    private static int texture,vao,skyFbo;
    private static final float[] shift=new float[3];
    private static boolean photonFailed,reported;
    private static java.lang.reflect.Field targets;
    private static java.lang.ref.WeakReference<Object> knownPack=new java.lang.ref.WeakReference<>(null);
    private static boolean preCloud;
    private static boolean earlySky(){
        try{
            var pack=net.irisshaders.iris.Iris.getCurrentPack().orElse(null);
            if(pack==null)return false;
            if(pack!=knownPack.get()){
                knownPack=new java.lang.ref.WeakReference<>(pack);
                photonFailed=reported=preCloud=false;
                preCloud=pack.getShaderPackOptions().getOptionSet().getBooleanOptions().containsKey("SLO_METEOR_SKY");
            }
            return !photonFailed && (preCloud||photon());
        }catch(LinkageError|RuntimeException ex){return photon();}
    }
    private static boolean photon(){
        if(photonFailed)return false;
        try{
            String name=net.irisshaders.iris.Iris.getCurrentPackName();
            return name!=null && name.toLowerCase(java.util.Locale.ROOT).contains("photon") && name.contains("SLO");
        }catch(LinkageError ex){photonFailed=true;return false;}
    }
    // Borrow the HDR sky attachment, never own or clear it.
    private static boolean skyTarget(){
        try{
            Object pipe=net.irisshaders.iris.Iris.getPipelineManager().getPipelineNullable();
            if(!(pipe instanceof net.irisshaders.iris.pipeline.IrisRenderingPipeline iris))return false;
            if(targets==null){
                targets=iris.getClass().getDeclaredField("renderTargets");
                targets.setAccessible(true);
            }
            var image=((net.irisshaders.iris.targets.RenderTargets)targets.get(iris)).get(0);
            if(image==null)return false;
            int id=iris.getFlippedAfterPrepare().contains(0)?image.getAltTexture():image.getMainTexture();
            if(!glIsTexture(id))return false;
            if(skyFbo==0)skyFbo=glGenFramebuffers();
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,skyFbo);
            glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,id,0);
            glDrawBuffer(GL_COLOR_ATTACHMENT0);
            if(glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)return false;
            glViewport(0,0,image.getWidth(),image.getHeight());
            if(!reported){LOG.info("SLO meteor pre-cloud sky {}x{}",image.getWidth(),image.getHeight());reported=true;}
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            LOG.warn("SLO meteor sky target unavailable",ex);return false;
        }
    }
    private static Program ribbon,sparks;
    private static MeteorPaths paths;
    private static long seed;
    private static boolean failed;
    private static final float[] rotation=new float[9];

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){
        MeteorEvent.client=null;playback=null;
        if(com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread())release();
    }
    private static void release(){
        if(skyFbo!=0)glDeleteFramebuffers(skyFbo);
        skyFbo=0;photonFailed=reported=false;
        if(texture!=0)glDeleteTextures(texture);
        if(vao!=0)glDeleteVertexArrays(vao);
        if(ribbon!=null)glDeleteProgram(ribbon.id);
        if(sparks!=null)glDeleteProgram(sparks.id);
        texture=vao=0;ribbon=sparks=null;paths=null;failed=false;
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        MeteorEvent show=MeteorEvent.client;
        if(show==null){
            if(vao!=0&&e.getStage()==RenderLevelStageEvent.Stage.AFTER_LEVEL)release();
            return;
        }
        if(failed)return;
        var stage=e.getStage();
        if(stage!=RenderLevelStageEvent.Stage.AFTER_LEVEL&&stage!=RenderLevelStageEvent.Stage.AFTER_SKY)return;
        boolean iris=IrisCompat.shaderPackInUse();
        boolean early=iris&&earlySky();
        if((iris&&!early)!=(stage==RenderLevelStageEvent.Stage.AFTER_LEVEL))return;
        var mc=Minecraft.getInstance();var level=mc.level;
        if(level==null||level.dimension()!=Level.OVERWORLD||(!early&&ClientThermalApi.enabled()))return;
        float partial=e.getPartialTick().getGameTimeDeltaPartialTick(false);
        if(playback!=show){
            playback=show;
            speed=MeteorSettings.speed.get().floatValue();
            rainSpeed=MeteorSettings.rainSpeed.get().floatValue();
        }
        int offset=MeteorEvent.clientSeek;
        float t=(offset+((level.getGameTime()-show.start()-offset)+partial)*speed)*.05f;
        if(t>=120){MeteorEvent.client=null;playback=null;release();return;}
        if(t<0)return;
        float rain=level.getRainLevel(partial);
        float visibility=(1-rain)*(1-.92f*level.getSkyDarken(partial))*Math.min(1,t)*Math.min(1,120-t);
        visibility*=MeteorSettings.brightness.get().floatValue();
        if(visibility<.002f)return;
        try(var state=NativeRenderState.capture()){
            if(early){
                if(!skyTarget()){photonFailed=true;return;}
            }else if(iris)mc.getMainRenderTarget().bindWrite(true);
            if(!early && glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING)!=0 && glGetFramebufferAttachmentParameteri(GL_DRAW_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE)==GL_NONE)return;
            if(ribbon==null)setup();
            if(paths==null||seed!=show.seed())upload(show.seed());
            var proj=e.getProjectionMatrix();
            var eye=e.getCamera().getPosition();
            var diff=new org.joml.Vector3f((float)((show.x()-eye.x)/4096.),(float)((show.y()-eye.y)/4096.),(float)((show.z()-eye.z)/4096.));
            new Matrix3f(e.getModelViewMatrix()).transform(diff);
            shift[0]=diff.x;shift[1]=diff.y;shift[2]=-diff.z;
            new Matrix3f(e.getModelViewMatrix()).rotateY((float)Math.toRadians(-show.yaw())).scale(-1,1,1)
                .scaleLocal(1,1,-1).get(rotation);
            glActiveTexture(GL_TEXTURE0);glBindSampler(0,0);glBindTexture(GL_TEXTURE_2D,texture);
            glBindVertexArray(vao);glDisable(GL_CULL_FACE);
            if(early)glDisable(GL_DEPTH_TEST);else glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL);glDepthMask(false);
            glEnable(GL_BLEND);glBlendEquation(GL_FUNC_ADD);
            glBlendFuncSeparate(early?GL_ONE:GL_ONE_MINUS_DST_COLOR,GL_ONE,GL_ZERO,GL_ONE);
            if(early)visibility*=1.15f;
            float focal=proj.m11()*.5f,aspect=proj.m11()/proj.m00();
            float span=Math.max(52* MeteorSettings.trail.get().floatValue(),18* MeteorSettings.fragmentTrail.get().floatValue());
            if(!MeteorEvent.clientSmallOnly)ribbon.draw(t,visibility,focal,aspect,2*(1+(int)Math.ceil(span*8)),4);
            int rainCount=(int)Math.round(1120*MeteorSettings.density.get());
            sparks.draw(t,visibility,focal,aspect,4,rainCount+(MeteorEvent.clientSmallOnly?0:2608));
            if(early)glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,0,0);
        }catch(Exception ex){
            release();failed=true;LOG.error("SLO meteor disabled until reconnect",ex);
        }
    }
    private static void upload(long key){
        paths=new MeteorPaths(key);seed=key;
        try(var ignored=new LightTileTexture.UnpackState()){
            glBindTexture(GL_TEXTURE_2D,texture);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA32F,MeteorPaths.N,4,0,GL_RGBA,GL_FLOAT,
                org.lwjgl.BufferUtils.createFloatBuffer(paths.data.length).put(paths.data).flip());
        }
    }
    private static void setup()throws IOException{
        try(var in=MeteorSky.class.getResourceAsStream("/assets/sablelightoverhaul/meteor/event.glsl")){
            String s=new String(in.readAllBytes(),StandardCharsets.UTF_8);
            ribbon=new Program(s,"STRIP","RIBBON");
            sparks=new Program(s,"QUADS","SPARK");
            vao=glGenVertexArrays();texture=glGenTextures();
        }
    }
    private static final class Program {
        final int heat,rainOnly,rain,comet,rate,id,time,view,eyeShift,starts,ends,focal,aspect,visibility;
        Program(String code,String vertex,String fragment){
            id=glCreateProgram();
            try{
                attach(code,vertex,GL_VERTEX_SHADER);
                attach(code,fragment,GL_FRAGMENT_SHADER);
                glLinkProgram(id);
                if(glGetProgrami(id,GL_LINK_STATUS)==0)throw new IllegalStateException(glGetProgramInfoLog(id));
            }catch(RuntimeException ex){glDeleteProgram(id);throw ex;}
            glUseProgram(id);glUniform1i(loc("paths"),0);
            heat=loc("heatView");rainOnly=loc("rainOnly");rain=loc("rainStyle");comet=loc("cometStyle");rate=loc("rainRate");
            eyeShift=loc("eyeShift");time=loc("t");view=loc("view");starts=loc("starts");ends=loc("ends");
            focal=loc("focal");aspect=loc("aspect");visibility=loc("visibility");
        }
        int loc(String s){return glGetUniformLocation(id,s);}
        void attach(String s,String tag,int type){
            int shader=glCreateShader(type);
            try{
                glShaderSource(shader,s.replace("#version 330","#version 330\n#define "+tag));
                glCompileShader(shader);
                if(glGetShaderi(shader,GL_COMPILE_STATUS)==0)throw new IllegalStateException(glGetShaderInfoLog(shader));
                glAttachShader(id,shader);
            }finally{glDeleteShader(shader);}
        }
        void draw(float t,float vis,float f,float a,int vertices,int instances){
            glUseProgram(id);glUniform3fv(eyeShift,shift);glUniform1f(time,t);glUniform1f(visibility,vis);
            glUniform1f(focal,f);glUniform1f(aspect,a);glUniformMatrix3fv(view,false,rotation);
            glUniform4fv(starts,paths.starts);glUniform4fv(ends,paths.ends);
            glUniform4f(rain,MeteorSettings.height.get()/4096f,MeteorSettings.density.get().floatValue(),
                MeteorSettings.length.get().floatValue(),MeteorSettings.width.get().floatValue());
            glUniform3f(comet,MeteorSettings.mainHeight.get().floatValue(),MeteorSettings.trail.get().floatValue(),MeteorSettings.fragmentTrail.get().floatValue());
            glUniform1i(heat,ClientThermalApi.enabled()?1:0);glUniform1f(rate,rainSpeed);glUniform1i(rainOnly,MeteorEvent.clientSmallOnly?1:0);
            glDrawArraysInstanced(GL_TRIANGLE_STRIP,0,vertices,instances);
        }
    }
}
