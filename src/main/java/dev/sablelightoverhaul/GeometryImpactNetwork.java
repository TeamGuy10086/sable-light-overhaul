package dev.sablelightoverhaul;

import java.util.function.Consumer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid=SableLightOverhaul.ID,bus=EventBusSubscriber.Bus.MOD)
public final class GeometryImpactNetwork {
    private GeometryImpactNetwork(){}
    public static Consumer<GeometryImpactPayload> receiver=p->{};
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").optional().playToClient(GeometryImpactPayload.TYPE,GeometryImpactPayload.CODEC,
            (payload,context)->context.enqueueWork(()->receiver.accept(payload)));
    }
}
