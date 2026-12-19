package dev.sablelightoverhaul;

import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Explicit visual-only broadcast, distinct from the existing local preview. */
@EventBusSubscriber(modid="sablelightoverhaul")
public record TitanEvent(ResourceLocation dimension,long tick,Vec3 origin) implements CustomPacketPayload {
    private static final Type<TitanEvent> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("sablelightoverhaul","titan_preview"));
    public Type<TitanEvent> type(){return ID;}
    public static volatile TitanEvent incoming;
    @EventBusSubscriber(modid="sablelightoverhaul",bus=EventBusSubscriber.Bus.MOD)
    public static final class Protocol {
        @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event){
            StreamCodec<RegistryFriendlyByteBuf,TitanEvent> codec=StreamCodec.of(
                (b,p)->b.writeResourceLocation(p.dimension).writeLong(p.tick).writeDouble(p.origin.x)
                        .writeDouble(p.origin.y).writeDouble(p.origin.z),
                b->new TitanEvent(b.readResourceLocation(),b.readLong(),new Vec3(b.readDouble(),b.readDouble(),b.readDouble())));
            event.registrar("titan1").optional().playToClient(ID,codec,
                (p,ctx)->ctx.enqueueWork(()->{incoming=p;}));
        }
    }
    private static int broadcast(net.minecraft.commands.CommandSourceStack source,Vec3 pos){
        var world=source.getLevel();
        var packet=new TitanEvent(world.dimension().location(),pos==null?Long.MIN_VALUE:world.getGameTime(),
                pos==null?Vec3.ZERO:pos);
        int sent=0;
        for(var p:world.players())if(p.connection.hasChannel(ID)){
            PacketDistributor.sendToPlayer(p,packet);sent++;
        }
        return sent;
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("slotitanall").requires(s->s.hasPermission(2))
            .then(Commands.literal("at").then(Commands.argument("center",Vec3Argument.vec3())
                .executes(c->broadcast(c.getSource(),Vec3Argument.getVec3(c,"center")))))
            .then(Commands.literal("stop").executes(c->broadcast(c.getSource(),null))));
    }
}
