package dev.sablelightoverhaul.client;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
/** Consume same-frame submissions after normal AFTER_PARTICLES producers, inside the world pipeline. */
@EventBusSubscriber(modid="sablelightoverhaul",value=Dist.CLIENT)
public final class ThermalWorldLines {
 private ThermalWorldLines(){}
 @SubscribeEvent(priority=EventPriority.LOWEST)
 public static void draw(RenderLevelStageEvent event){ThermalVision.renderWorldLines(event);}
}
