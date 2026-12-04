package dev.sablelightoverhaul;

import dev.sablelightoverhaul.lighting.LightingBlocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** One catalogue for every registered SLO item, including block items and munitions. */
public final class CreativeTabs {
    private static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SableLightOverhaul.ID);

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.sablelightoverhaul"))
            .icon(() -> LightingBlocks.SPOTLIGHT_ITEM.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                for (Item item : BuiltInRegistries.ITEM) {
                    if (SableLightOverhaul.ID.equals(BuiltInRegistries.ITEM.getKey(item).getNamespace())) {
                        output.accept(item);
                    }
                }
            }).build());
    }

    private CreativeTabs() {}

    public static void register(IEventBus bus) {
        TABS.register(bus);
    }
}
