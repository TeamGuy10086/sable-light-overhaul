package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.SableLightOverhaul;
import dev.sablelightoverhaul.MissileLaunchModel;
import dev.sablelightoverhaul.api.ClientMissileLaunchApi.*;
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
public final class MissileLaunchClient {
    private static final int MAX_FLAMES=64,MAX_SMOKE=512,MAX_IDS=1024;
    private static final Map<Object,Entry> entries=new LinkedHashMap<>();
    private static final Map<Object,Long> retired=new HashMap<>();
    private static final List<MissileLaunchSmokeParticle> smoke=new ArrayList<>();
    private static SpriteSet sprites;private static ClientLevel world;private static int epoch;
    private MissileLaunchClient(){}
    static void sprites(SpriteSet value){sprites=value;}
    private static void clear(){for(var e:entries.values())e.flame.remove();for(var p:smoke)p.remove();entries.clear();smoke.clear();retired.clear();world=null;}
    private static double now(ClientLevel level,float partial){return (level.getGameTime()+partial)/20.;}
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var level=Minecraft.getInstance().level;
        if(level==null||world!=level||epoch!=ClientFlashes.visualEpoch()||!ClientFlashes.effectsEnabled()){clear();return;}
        smoke.removeIf(p->!p.isAlive());retired.entrySet().removeIf(e->level.getGameTime()-e.getValue()>200);
        var iterator=entries.entrySet().iterator();
        while(iterator.hasNext()){
            var row=iterator.next();var e=row.getValue();e.sample(0);
            if(e.state.finished(now(level,0))){e.flame.remove();iterator.remove();retired.put(row.getKey(),level.getGameTime());}
        }
    }
    public static boolean submit(ClientLevel level,Object id,long seed,Source source){
        var mc=Minecraft.getInstance();
        if(level==null||level!=mc.level||sprites==null)return false;
        if(!ClientFlashes.prepareEffects(level))return true;
        if(world!=level||epoch!=ClientFlashes.visualEpoch()){clear();world=level;epoch=ClientFlashes.visualEpoch();}
        var existing=entries.get(id);
        if(existing!=null){if(!existing.stopped)existing.source=source;return true;}
        retired.entrySet().removeIf(e->level.getGameTime()-e.getValue()>200);
        if(retired.containsKey(id))return true;
        if(entries.size()>=MAX_FLAMES||entries.size()+retired.size()>=MAX_IDS)return true;
        var entry=new Entry(level,seed,source);entries.put(id,entry);
        entry.sample(mc.getTimer().getGameTimeDeltaPartialTick(true));mc.particleEngine.add(entry.flame);return true;
    }
    public static void stop(ClientLevel level,Object id){if(level!=null&&level==world){var e=entries.get(id);if(e!=null)e.stop(now(level,0));}}
    static final class Entry {
        final ClientLevel level;final int bornEpoch=ClientFlashes.visualEpoch();final long seed;final MissileLaunchModel.State state=new MissileLaunchModel.State();
        final MissileLaunchFlameParticle flame;Source source;Frame frame;boolean stopped,mouthHandled;double shapePower;
        Entry(ClientLevel level,long seed,Source source){this.level=level;this.seed=seed;this.source=source;flame=new MissileLaunchFlameParticle(level,this);}
        void stop(double now){stopped=true;source=null;state.stop(now);}
        boolean valid(){return level==Minecraft.getInstance().level&&bornEpoch==ClientFlashes.visualEpoch()&&ClientFlashes.effectsEnabled();}
        Frame sample(float partial){
            if(!valid())return null;
            double time=now(level,partial);
            if(!stopped){
                var current=source.sample(level,partial);
                if(current==null){stop(time);return frame;}
                frame=current;flame.locate(frame);
                if(current.emitting()&&current.power()>0)shapePower=current.power();
                if(current.hotProfile()!=null&&!mouthHandled){mouthHandled=true;if(current.power()>0&&dev.sablelightoverhaul.AaHotLaunchModel.mouthVisible(current.hotProfile()))release(level,current,seed);}
                if(state.update(time,current.power(),current.emitting())&&current.hotProfile()==null)release(level,current,seed);
            }
            return frame;
        }
        double energy(float partial){return state.energy(now(level,partial));}
    }
    private static void release(ClientLevel level,Frame frame,long seed){
        var mc=Minecraft.getInstance();if(mc.player==null||(frame.smoke()==null?frame.nozzle():frame.smoke().origin()).distanceToSqr(mc.player.position())>256*256)return;
        smoke.removeIf(p->!p.isAlive());int count=Math.min((frame.smoke()==null?MissileLaunchModel.smokeCount(seed):frame.smoke().count()),MAX_SMOKE-smoke.size());
        Vec3 axis=frame.smoke()==null?frame.backwards():frame.smoke().direction();
        Vec3 side=axis.cross(Math.abs(axis.y)>.9?new Vec3(1,0,0):new Vec3(0,1,0)).normalize(),up=axis.cross(side);
        var rng=RandomSource.create(seed);
        for(int i=0;i<count;i++){
            double angle=rng.nextDouble()*Math.PI*2;Vec3 radial=side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            var p=new MissileLaunchSmokeParticle(level,frame,radial,rng,sprites);smoke.add(p);mc.particleEngine.add(p);
        }
    }
}
