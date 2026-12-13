package dev.sablelightoverhaul.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

@EventBusSubscriber(modid="sablelightoverhaul",value=Dist.CLIENT)
public final class DebrisMeshResidencyEvents {
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        if(ModList.get().isLoaded("flywheel"))DebrisMeshResidency.releaseAll();
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e) {
        if(e.getLevel().isClientSide() && ModList.get().isLoaded("flywheel"))DebrisMeshResidency.releaseAll();
    }
}
