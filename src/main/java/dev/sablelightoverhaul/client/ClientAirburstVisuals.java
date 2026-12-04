package dev.sablelightoverhaul.client;

import java.util.LinkedHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid="sablelightoverhaul",value=Dist.CLIENT)
public final class ClientAirburstVisuals {
    private static final LinkedHashSet<Object> recent=new LinkedHashSet<>();
    private static ClientLevel world;
    private static int epoch,count;
    private static long tick=Long.MIN_VALUE;
    private ClientAirburstVisuals(){}
    static boolean claim(Object id,long now){
        if(!recent.add(id))return false;
        while(recent.size()>2048)recent.removeFirst();
        if(tick!=now){tick=now;count=0;}
        if(count>=64)return false;count++;return true;
    }
    static void clear(){recent.clear();world=null;count=0;tick=Long.MIN_VALUE;}
    public static boolean spawn(ClientLevel level,Object id,Vec3 at,float power,boolean geometry,boolean sparks){
        if(level==null)return false;
        var mc=Minecraft.getInstance();if(level!=mc.level||!MuzzleClientConfig.SPEC.isLoaded())return false;
        if(world!=level||epoch!=ClientFlashes.visualEpoch()){clear();world=level;epoch=ClientFlashes.visualEpoch();}
        if(recent.contains(id))return true;
        if(!ClientFlashes.effectsEnabled()||!ImpactExplosionConfig.enabled.get()){claim(id,ProjectileStreaks.visualTick());return true;}
        if(!MissileSmokeMesh.available(level))return false;
        if(!claim(id,ProjectileStreaks.visualTick()))return true;
        if(mc.player!=null&&at.distanceToSqr(mc.player.position())>2048.0*2048)return true;
        ImpactExplosionSmoke.explicitAirburst(level,at,power,geometry,sparks);return true;
    }
    @SubscribeEvent public static void lifecycle(ClientTickEvent.Post event){
        if(world!=Minecraft.getInstance().level||epoch!=ClientFlashes.visualEpoch())clear();
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){clear();}
}
