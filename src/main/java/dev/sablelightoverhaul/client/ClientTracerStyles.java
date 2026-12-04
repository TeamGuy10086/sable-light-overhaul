package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.TracerSourcePolicy;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid="sablelightoverhaul",value=Dist.CLIENT)
public final class ClientTracerStyles {
    private static final TracerSourcePolicy SOURCES=new TracerSourcePolicy();
    private ClientTracerStyles(){}
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){SOURCES.bind(Minecraft.getInstance().level);}
    public static boolean declare(ClientLevel world,UUID source,double length){
        var current=Minecraft.getInstance().level;SOURCES.bind(current);
        if(world==null||world!=current)return false;SOURCES.declare(world,source,length);return true;
    }
    public static boolean declare(ClientLevel world,UUID source,double length,double minimumTravel){
        var current=Minecraft.getInstance().level;SOURCES.bind(current);
        if(world==null||world!=current)return false;SOURCES.declare(world,source,length,minimumTravel);return true;
    }
    public static TracerSourcePolicy.Style style(ClientLevel world,UUID source){
        var current=Minecraft.getInstance().level;SOURCES.bind(current);
        return world==current?SOURCES.findStyle(world,source):null;
    }
    public static void clear(ClientLevel world,UUID source){SOURCES.clear(world,source);}
    public static double length(ClientLevel world,UUID source){
        var current=Minecraft.getInstance().level;SOURCES.bind(current);
        return world==current?SOURCES.find(world,source):Double.NaN;
    }
}
