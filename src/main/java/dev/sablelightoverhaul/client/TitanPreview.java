package dev.sablelightoverhaul.client;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.logging.LogUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import org.joml.Matrix4f;
import static org.lwjgl.opengl.GL32C.*;

@EventBusSubscriber(modid="sablelightoverhaul",value=Dist.CLIENT)
public final class TitanPreview {
    private static ClientLevel level;
    private static Vec3 origin;
    private static TitanGround terrain;
    private static double start;
    private static CloudPass pass;
    private static Frame pending;
    private static boolean drawn;
    private static final TitanTiming.Exposure exposure=new TitanTiming.Exposure();
    private static float white,flashGain;
    private static void whiteout(RenderLevelStageEvent event,double t,Matrix4f vp){
        var mc=Minecraft.getInstance();
        if(t>=1.6 || mc.screen!=null || mc.getOverlay()!=null)return;
        boolean visible=false;
        if(t<TitanTiming.WINDOW){
            Vec3 eye=event.getCamera().getPosition();
            Vec3 v=origin.add(0,.35,0).subtract(eye);
            var clip=vp.transform(new org.joml.Vector4f((float)v.x,(float)v.y,(float)v.z,1));
            if(v.lengthSqr()<1e-8 || TitanTiming.onScreen(clip.x,clip.y,clip.w)){
                double extent=Math.min(v.length(),mc.options.getEffectiveRenderDistance()*16.);
                Vec3 end=eye.add(v.normalize().scale(Math.max(0.,extent-.5)));
                var hit=level.clip(new net.minecraft.world.level.ClipContext(eye,end,
                        net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE,event.getCamera().getEntity()));
                visible=hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS;
            }
        }
        white=(float)exposure.sample(t,visible);
        flashGain=(float)TitanTiming.flashGain(t);
    }
    @SubscribeEvent public static void flash(RenderFrameEvent.Post event){
        if(white<=0)return;
        var mc=Minecraft.getInstance();
        if(mc.level!=level || mc.screen!=null || mc.getOverlay()!=null)return;
        var stack=com.mojang.blaze3d.systems.RenderSystem.getModelViewStack();
        stack.pushMatrix();
        try{
            stack.translation(0,0,10000f-net.neoforged.neoforge.client.ClientHooks.getGuiFarPlane());
            com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
            var gui=new net.minecraft.client.gui.GuiGraphics(mc,mc.renderBuffers().bufferSource());
            double gain=flashGain*mc.options.screenEffectScale().get();
            if(gain<=0)return;
            var out=gui.bufferSource().getBuffer(net.minecraft.client.renderer.RenderType.gui());
            int nx=48,ny=30;
            for(int j=0;j<ny;j++)for(int i=0;i<nx;i++)for(int k=0;k<4;k++){
                float x=(i+(k>=2?1:0))/(float)nx;
                float y=(j+((k==1||k==2)?1:0))/(float)ny;
                int alpha=(int)Math.round(255*gain*TitanTiming.coverage(white,2*x-1,2*y-1));
                out.addVertex(x*gui.guiWidth(),y*gui.guiHeight(),900).setColor(255,255,255,alpha);
            }
            gui.flush();
        }finally{
            stack.popMatrix();
            com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
        }
    }
    private static final float[] lobes=new float[96];

    @SubscribeEvent public static void commands(RegisterClientCommandsEvent e){
        e.getDispatcher().register(Commands.literal("slotitan")
            .executes(c->begin(620))
            .then(Commands.literal("start").executes(c->begin(620))
                .then(Commands.argument("distance",DoubleArgumentType.doubleArg(0,1400))
                    .executes(c->begin(DoubleArgumentType.getDouble(c,"distance")))))
            .then(Commands.literal("at")
                .then(Commands.argument("x",DoubleArgumentType.doubleArg(-30000000,30000000))
                .then(Commands.argument("y",DoubleArgumentType.doubleArg(-2048,2048))
                .then(Commands.argument("z",DoubleArgumentType.doubleArg(-30000000,30000000))
                    .executes(c->place(new Vec3(DoubleArgumentType.getDouble(c,"x"),
                        DoubleArgumentType.getDouble(c,"y"),DoubleArgumentType.getDouble(c,"z"))))))))
            .then(Commands.literal("seek").then(Commands.argument("seconds",DoubleArgumentType.doubleArg(0,105))
                .executes(c->seek(DoubleArgumentType.getDouble(c,"seconds")))))
            .then(Commands.literal("stop").executes(c->{stop();return 1;})));
    }
    private static final org.joml.Vector4f opening=new org.joml.Vector4f();
    private static final org.joml.Vector4f radiant=new org.joml.Vector4f();
    private static double age(Minecraft mc){
        return (mc.levelRenderer.getTicks()+(double)mc.getTimer().getGameTimeDeltaPartialTick(true)-start)/20;
    }
    static org.joml.Vector4f light(){
        var mc=Minecraft.getInstance();
        if(level==null || level!=mc.level || ThermalVision.enabled())return radiant.zero();
        double t=age(mc);
        Vec3 v=origin.subtract(mc.gameRenderer.getMainCamera().getPosition());
        return radiant.set((float)v.x,(float)(v.y+TitanTiming.height(t)),(float)v.z,(float)TitanTiming.energy(t));
    }
    @SubscribeEvent public static void shake(ViewportEvent.ComputeCameraAngles event){
        if(level==null)return;
        var mc=Minecraft.getInstance();
        if(mc.level!=level || event.getCamera()!=mc.gameRenderer.getMainCamera())return;
        Vec3 offset=event.getCamera().getPosition().subtract(origin);
        double t=age(mc), r=terrain.waveRange(offset), u=t-TitanTiming.arrival(r);
        double scale=mc.options.damageTiltStrength().get();
        if(scale<=0)return;
        double rumble=terrain==null?0:terrain.dustAt(t,offset)*scale;
        if(rumble>0){
            event.setPitch(event.getPitch()+(float)(rumble*(.085*Math.sin(13*t)+.036*Math.sin(21.7*t))));
            event.setYaw(event.getYaw()+(float)(rumble*(.046*Math.sin(10.4*t)+.022*Math.sin(17*t))));
            event.setRoll(event.getRoll()+(float)(rumble*.059*Math.sin(11.6*t)));
        }
        double strength=terrain.shock(offset,t,r)*scale;
        if(strength<=0)return;
        event.setPitch(event.getPitch()+(float)(strength*(1.55*Math.sin(48*u)+.54*Math.sin(93*u))));
        event.setYaw(event.getYaw()+(float)(strength*.68*Math.sin(69*u)));
        event.setRoll(event.getRoll()+(float)(strength*.92*Math.sin(37*u)));
    }
    private static double smooth(double v){
        v=Math.clamp(v,0.,1.);
        return v*v*(3-2*v);
    }
    public static float skyBrightness(float base){
        if(level==null || IrisCompat.shaderPackInUse())return base;
        return base+(1f-base)*opening().y;
    }
    static org.joml.Vector4f opening(){
        var mc=Minecraft.getInstance();
        if(level==null || level!=mc.level || ThermalVision.enabled())return opening.zero();
        double age=(mc.levelRenderer.getTicks()+(double)mc.getTimer().getGameTimeDeltaPartialTick(true)-start)/20;
        Vec3 v=origin.subtract(mc.gameRenderer.getMainCamera().getPosition());
        return opening.set((float)v.x,(float)(smooth(age/TitanTiming.FLASH_SCALE/.11)*(1-smooth((age/TitanTiming.FLASH_SCALE-1.4)/6.6))*(1-smooth((v.length()-500)/500))),(float)v.z,(float)(TitanTiming.cloudRadius(age)));
    }
    private static int begin(double distance){
        var mc=Minecraft.getInstance();
        var player=mc.player;
        if(player==null)return 0;

        double yaw=Math.toRadians(player.getYRot());
        return place(player.position().add(-Math.sin(yaw)*distance,0,Math.cos(yaw)*distance));
    }
    private static int place(Vec3 center){
        var mc=Minecraft.getInstance();
        var player=mc.player;
        if(player==null || mc.level==null)return 0;
        exposure.reset();white=0;
        origin=center;
        terrain=new TitanGround(center);
        level=mc.level;
        start=mc.levelRenderer.getTicks();
        pending=null;
        player.displayClientMessage(Component.literal("Titan | "+origin.toString()+" | /slotitan stop"),true);
        return 1;
    }
    private static int seek(double seconds){
        var mc=Minecraft.getInstance();
        if(level==null || level!=mc.level)return 0;
        exposure.reset();white=0;
        start=mc.levelRenderer.getTicks()-20*seconds;
        pending=null;
        return 1;
    }
    private static void stop(){level=null;origin=null;terrain=null;pending=null;}
    @SubscribeEvent public static void reset(RenderFrameEvent.Pre e){
        pending=null; drawn=false;white=0;
        var mc=Minecraft.getInstance();
        if(level!=null && mc.level!=level)stop();
        var incoming=dev.sablelightoverhaul.TitanEvent.incoming;
        if(incoming==null)return;
        dev.sablelightoverhaul.TitanEvent.incoming=null;
        if(mc.level==null || !mc.level.dimension().location().equals(incoming.dimension()))return;
        if(incoming.tick()==Long.MIN_VALUE){stop();return;}
        Vec3 v=incoming.origin();
        if(!Double.isFinite(v.x+v.y+v.z) || Math.abs(v.x)>3.e7 || Math.abs(v.z)>3.e7 || Math.abs(v.y)>2048)return;
        long elapsed=Math.max(0,mc.level.getGameTime()-incoming.tick());
        if(elapsed<2120 && place(v)==1)start-=elapsed;
    }
    static boolean waiting(){return pending!=null && !drawn;}
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(level==null || drawn)return;
        boolean capture=e.getStage()==RenderLevelStageEvent.Stage.AFTER_PARTICLES;
        if(!capture && e.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL)return;
        var mc=Minecraft.getInstance();
        double age=(mc.levelRenderer.getTicks()+ (double)e.getPartialTick().getGameTimeDeltaPartialTick(true)-start)/20;
        if(mc.level!=level || age>=106 || age<0){stop();return;}
        if(capture && (ThermalVision.enabled() || !IrisCompat.shaderPackInUse() || !IrisCompat.premultipliedParticles()))return;
        terrain.update(level,mc.levelRenderer.getTicks());
        Matrix4f vp=new Matrix4f(e.getProjectionMatrix()).mul(e.getModelViewMatrix());
        whiteout(e,age,vp);
        // Warm up the real volume while the opening flash covers the scene.
        pending=new Frame(vp.invert(),
            e.getCamera().getPosition().subtract(origin),(float)age);
        if(!capture)submit(0);
    }
    static void submit(int hdr){
        if(!waiting() || level!=Minecraft.getInstance().level)return;
        try(var unpack=new LightTileTexture.UnpackState()){
            if(pass==null)pass=new CloudPass("titan.frag");
            Frame frame=pending;
            pass.drawTitan(hdr,Minecraft.getInstance().getMainRenderTarget(),frame);
            drawn=true;
        }catch(CloudPass.MissingTarget ex){
            pending=null;
        }catch(RuntimeException ex){
            stop();
            LogUtils.getLogger().error("Titan preview stopped",ex);
        }
    }
    record Frame(Matrix4f inverse,Vec3 eye,float age){
        void upload(int program,int texture){
            terrain.bind(texture,program);
            var options=Minecraft.getInstance().options;
            glUniform1f(glGetUniformLocation(program,"screenStrength"),options.screenEffectScale().get().floatValue());
            glUniform3f(glGetUniformLocation(program,"eye"),(float)eye.x,(float)eye.y,(float)eye.z);
            glUniform1f(glGetUniformLocation(program,"age"),age);
            glUniform1i(glGetUniformLocation(program,"thermal"),ThermalVision.enabled()?1:0);
            double flow=age*TitanTiming.FLOW_RATE;
            double phase=.048*flow+2.92*(1-Math.exp(-flow/14.));
            double lift=7.*flow+242.*(1.-Math.exp(-flow/18.));
            glUniform3f(glGetUniformLocation(program,"flowClock"),(float)phase,(float)lift,(float)(phase*.82));
            for(int i=0;i<24;i++){
                double a=i*Math.PI/12;
                double spin=phase*(.95+.105*Math.sin(3*a+.3)+.08*Math.cos(5*a))
                    +(i%2)*Math.PI+1.02*Math.sin(4*a+.4)+.47*Math.cos(7*a);
                double az=a+.055*Math.sin(.54*spin+2*a);
                double r=.696+.158*Math.sin(spin);
                lobes[i*4]=(float)(r*Math.cos(az));
                lobes[i*4+1]=(float)(.45*Math.cos(spin)-.02+.107*Math.cos(3*a+phase*.57));
                lobes[i*4+2]=(float)(r*Math.sin(az));
                lobes[i*4+3]=(float)(.69+.085*Math.sin(7*a+.68*phase)+.04*Math.cos(spin));
            }
            glUniform4fv(glGetUniformLocation(program,"rolls[0]"),lobes);

        }
    }
}
