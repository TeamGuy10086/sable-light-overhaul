package dev.sablelightoverhaul.lighting;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** A small settings transaction on open/save, never per-particle traffic. */
public record DownwashSettingsPayload(SourceAnchor anchor,DownwashSettings settings,int tilt) implements CustomPacketPayload {
    public DownwashSettingsPayload {if(anchor==null||settings==null||tilt<0||tilt>60||tilt%20!=0)throw new IllegalArgumentException("downwash edit");}
    public static final Type<DownwashSettingsPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("sablelightoverhaul","downwash_settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf,DownwashSettingsPayload> CODEC=StreamCodec.of((b,p)->{
        b.writeBoolean(p.anchor.ship()!=null);if(p.anchor.ship()!=null)b.writeUUID(p.anchor.ship());b.writeBlockPos(p.anchor.pos());p.settings.write(b);b.writeByte(p.tilt);
    },b->{var ship=b.readBoolean()?b.readUUID():null;return new DownwashSettingsPayload(new SourceAnchor(ship,b.readBlockPos()),DownwashSettings.read(b),b.readUnsignedByte());});
    @Override public Type<DownwashSettingsPayload> type(){return TYPE;}
    public record Apply(DownwashSettingsPayload data) implements CustomPacketPayload {
        public static final Type<Apply> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("sablelightoverhaul","downwash_settings_apply"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Apply> CODEC=DownwashSettingsPayload.CODEC.map(Apply::new,Apply::data);
        @Override public Type<Apply> type(){return TYPE;}
    }
    public static void open(ServerPlayer player,DownwashBlockEntity be){
        if(!player.connection.hasChannel(TYPE)){player.displayClientMessage(Component.translatable("sablelightoverhaul.downwash.noChannel"),true);return;}
        PacketDistributor.sendToPlayer(player,new DownwashSettingsPayload(SourceAnchor.capture(be.getLevel(),be.getBlockPos()),be.settings(),be.tilt()));
    }
    public static void apply(ServerPlayer player,DownwashSettingsPayload edit){
        var level=player.serverLevel();var pos=edit.anchor.resolve(level);
        if(pos==null||!level.hasChunkAt(pos)||!player.mayBuild()||player.isSpectator()||!BlockOwners.canEdit(player,level,pos))return;
        var at=edit.anchor.world(level,pos,Vec3.atCenterOf(pos));
        if(at==null||at.distanceToSqr(player.position())>64||!(level.getBlockEntity(pos) instanceof DownwashBlockEntity be))return;
        be.configure(edit.settings,edit.tilt);
    }
}
