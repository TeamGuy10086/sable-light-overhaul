package dev.sablelightoverhaul.meteor;

import com.mojang.brigadier.arguments.*;
import net.minecraft.commands.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid="sablelightoverhaul")
public record MeteorEvent(long start,long seed,float yaw,double x,double y,double z) implements CustomPacketPayload {
    private static final Type<MeteorEvent> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("sablelightoverhaul","meteor_v2"));
    public Type<MeteorEvent> type(){return TYPE;}
    // Keep the original v2 wire format for older peers. New peers also get the command seek point.
    private static int seek;
    private static boolean smallOnly;
    public static volatile boolean clientSmallOnly;
    // Only rain-only events need an additional channel. Legacy clients must not invent a comet.
    public record Rain(MeteorEvent event) implements CustomPacketPayload {
        static final Type<Rain> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("sablelightoverhaul","meteor_rain"));
        public Type<Rain> type(){return ID;}
    }
    public static volatile int clientSeek;
    public record Timed(MeteorEvent event,int offset) implements CustomPacketPayload {
        static final Type<Timed> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("sablelightoverhaul","meteor_v3"));
        public Type<Timed> type(){return ID;}
    }
    private static void accept(MeteorEvent p,int offset,boolean rain){
        clientSmallOnly=rain;
        clientSeek=offset;
        client=p.start==Long.MIN_VALUE || !Float.isFinite(p.yaw)||!Double.isFinite(p.x+p.y+p.z)?null:p;
    }
    static MeteorEvent server;
    public static volatile MeteorEvent client;
    @EventBusSubscriber(modid="sablelightoverhaul",bus=EventBusSubscriber.Bus.MOD)
    public static final class Protocol {
        @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event){
            StreamCodec<RegistryFriendlyByteBuf,MeteorEvent> codec=StreamCodec.of(
                (buf,p)->buf.writeLong(p.start).writeLong(p.seed).writeFloat(p.yaw).writeDouble(p.x).writeDouble(p.y).writeDouble(p.z),
                buf->new MeteorEvent(buf.readLong(),buf.readLong(),buf.readFloat(),buf.readDouble(),buf.readDouble(),buf.readDouble()));
            event.registrar("meteor2").optional().playToClient(TYPE,codec,(p,ctx)->ctx.enqueueWork(()->accept(p,0,false)));
            StreamCodec<RegistryFriendlyByteBuf,Timed> timed=StreamCodec.of(
                (b,p)->{codec.encode(b,p.event);b.writeInt(p.offset);},
                b->new Timed(codec.decode(b),Math.clamp(b.readInt(),0,2380)));
            event.registrar("meteor3").optional().playToClient(Timed.ID,timed,
                (p,ctx)->ctx.enqueueWork(()->accept(p.event,p.offset,false)));
            StreamCodec<RegistryFriendlyByteBuf,Rain> rain=StreamCodec.of(
                (b,p)->codec.encode(b,p.event), b->new Rain(codec.decode(b)));
            event.registrar("meteorRain1").optional().playToClient(Rain.ID,rain,
                (p,ctx)->ctx.enqueueWork(()->accept(p.event,0,true)));
        }
    }
    private static void sync(ServerPlayer p){
        if(smallOnly){
            if(p.connection.hasChannel(Rain.ID))PacketDistributor.sendToPlayer(p,new Rain(server));
            return;
        }
        if(p.connection.hasChannel(Timed.ID)) PacketDistributor.sendToPlayer(p,new Timed(server,seek));
        else if(p.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(p,server);
    }
    @SubscribeEvent public static void join(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p && server!=null && server.start!=Long.MIN_VALUE && p.serverLevel().getGameTime()-server.start-seek<(2400-seek)*4L)sync(p);
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent e){server=null;}
    @SubscribeEvent public static void night(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event){
        var level=event.getServer().overworld();
        long clock=level.getDayTime();
        if(level.getGameTime()%20!=0 || level.players().isEmpty() || !MeteorNight.isNight(clock))return;
        var record=level.getDataStorage().computeIfAbsent(NightRecord.FACTORY,"slo_meteor_night");
        long day=Math.floorDiv(clock,24000L);
        if(!MeteorNight.eligible(clock,record.night,level.players().size()))return;
        var eligible=level.players().stream().filter(p->!p.isSpectator() && !(p instanceof net.neoforged.neoforge.common.util.FakePlayer)).toList();
        if(eligible.isEmpty())return;
        record.night=day;
        record.setDirty();
        var random=net.minecraft.util.RandomSource.create();
        var roll=MeteorNight.select(eligible.size(),
            dev.sablelightoverhaul.lighting.LightingCommon.METEOR_CHANCE.get(),
            dev.sablelightoverhaul.lighting.LightingCommon.METEOR_COMET_CHANCE.get(),random::nextDouble);
        if(roll==null)return;
        // Never interrupt an ongoing manual preview.
        if(server!=null && server.start!=Long.MIN_VALUE && level.getGameTime()-server.start<2400)return;
        var anchor=eligible.get(roll.player());
        seek=0;
        smallOnly=!roll.comet();
        server=new MeteorEvent(level.getGameTime(),random.nextLong(),anchor.getYRot(),anchor.getX(),anchor.getY(),anchor.getZ());
        event.getServer().getPlayerList().getPlayers().forEach(MeteorEvent::sync);
    }
    private static int play(CommandSourceStack s,long seed,float sec){
        if(s.getLevel().dimension()!=Level.OVERWORLD){
            s.sendFailure(Component.translatable("sablelightoverhaul.meteor.overworld_only"));return 0;
        }
        var origin=s.getPosition();
        smallOnly=false;
        seek=Math.max(0,Math.round(sec*20));
        server=new MeteorEvent(sec<0?Long.MIN_VALUE:s.getLevel().getGameTime()-Math.round(sec*20),seed,s.getRotation().y,origin.x,origin.y,origin.z);
        s.getServer().getPlayerList().getPlayers().forEach(MeteorEvent::sync);
        s.sendSuccess(() -> sec < 0
            ? Component.translatable("sablelightoverhaul.meteor.stopped")
            : Component.translatable("sablelightoverhaul.meteor.started", seed, sec, s.getRotation().y), true);
        return 1;
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("slometeor").requires(s->s.hasPermission(2))
            .then(Commands.literal("stop").executes(c->play(c.getSource(),0,-1)))
            .then(Commands.literal("start").executes(c->play(c.getSource(),204,0))
                .then(Commands.argument("seed",LongArgumentType.longArg()).executes(c->play(c.getSource(),LongArgumentType.getLong(c,"seed"),0))
                    .then(Commands.argument("second",FloatArgumentType.floatArg(0,119)).executes(c->play(c.getSource(),LongArgumentType.getLong(c,"seed"),FloatArgumentType.getFloat(c,"second")))))));
    }
}
