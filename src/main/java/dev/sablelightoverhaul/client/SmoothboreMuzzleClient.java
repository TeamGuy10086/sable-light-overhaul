package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.SableLightOverhaul;
import dev.sablelightoverhaul.api.ClientSmoothboreMuzzleApi.Source;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid=SableLightOverhaul.ID,value=Dist.CLIENT)
public final class SmoothboreMuzzleClient {
    private SmoothboreMuzzleClient(){}
    private static SpriteSet sprites;
    private static ClientLevel world;
    private static int epoch;
    private static final Map<Object,Long> seen=new HashMap<>();
    private static final List<SmoothboreMuzzleParticle> live=new ArrayList<>();
    static void sprites(SpriteSet value){sprites=value;}
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var level=Minecraft.getInstance().level;
        if(level==null||world!=level||epoch!=ClientFlashes.visualEpoch()||!ClientFlashes.effectsEnabled()||!SmoothboreMuzzleConfig.ENABLED.get())clear();
        else {live.removeIf(p->!p.isAlive());seen.entrySet().removeIf(e->level.getGameTime()-e.getValue()>200);}
    }
    private static void clear(){for(var p:live)p.remove();live.clear();seen.clear();world=null;}
    public static boolean fire(ClientLevel level,Object id,long seed,double diameter,Source source){
        var mc=Minecraft.getInstance();
        if(level==null||level!=mc.level||sprites==null||!MuzzleClientConfig.SPEC.isLoaded())return false;
        if(!SmoothboreMuzzleConfig.ENABLED.get()||!ClientFlashes.prepareEffects(level))return true;
        if(world!=level||epoch!=ClientFlashes.visualEpoch()){clear();world=level;epoch=ClientFlashes.visualEpoch();}
        live.removeIf(p->!p.isAlive());
        seen.entrySet().removeIf(e->level.getGameTime()-e.getValue()>200);
        if(seen.containsKey(id)||seen.size()>=256)return true;
        seen.put(id,level.getGameTime());
        var pose=source.sample(level,mc.getTimer().getGameTimeDeltaPartialTick(true));
        if(pose==null||mc.player==null||pose.muzzle().distanceToSqr(mc.player.position())>256*256)return true;
        var settings=SmoothboreMuzzleConfig.snapshot();double size=diameter*settings.scale();
        int count=settings.puffs()+1;
        if(live.size()+count>512)return true;
        var rng=RandomSource.create(seed);Vec3 axis=pose.axis();
        Vec3 side=axis.cross(Math.abs(axis.y)>.9?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        Vec3 up=axis.cross(side);
        for(int i=0;i<count;i++){
            double angle=rng.nextDouble()*Math.PI*2;
            Vec3 radial=side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            var p=new SmoothboreMuzzleParticle(level,pose,source,i==0,radial,size,settings,rng,sprites);
            live.add(p);mc.particleEngine.add(p);
        }
        return true;
    }
}
