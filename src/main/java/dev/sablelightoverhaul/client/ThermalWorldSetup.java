package dev.sablelightoverhaul.client;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
@EventBusSubscriber(modid="sablelightoverhaul",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class ThermalWorldSetup {
 private ThermalWorldSetup(){}
 @SubscribeEvent public static void setup(FMLClientSetupEvent e){e.enqueueWork(MianbaoThermalSmoke::prepare);}
}
