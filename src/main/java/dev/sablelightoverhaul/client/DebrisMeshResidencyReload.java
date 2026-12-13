package dev.sablelightoverhaul.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

@EventBusSubscriber(modid="sablelightoverhaul",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class DebrisMeshResidencyReload {
    @SubscribeEvent public static void register(RegisterClientReloadListenersEvent e) {
        if(ModList.get().isLoaded("flywheel"))e.registerReloadListener((ResourceManagerReloadListener)manager->DebrisMeshResidency.releaseAll());
    }
}
