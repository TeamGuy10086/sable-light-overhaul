package dev.sablelightoverhaul;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Optional extension of the styled impact. Exactly one impact packet is sent per viewer. */
public record ScaledFireballPayload(StyledImpactPayload impact, double scale) implements CustomPacketPayload {
    public ScaledFireballPayload {
        if (!Double.isFinite(scale) || scale <= 0 || scale > 8) throw new IllegalArgumentException("fireball scale");
    }
    public static final Type<ScaledFireballPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SableLightOverhaul.ID,"scaled_fireball_v1"));
    public static final StreamCodec<RegistryFriendlyByteBuf,ScaledFireballPayload> CODEC = StreamCodec.of(
            (buf,value)->{ StyledImpactPayload.CODEC.encode(buf,value.impact); buf.writeDouble(value.scale); },
            buf->new ScaledFireballPayload(StyledImpactPayload.CODEC.decode(buf),buf.readDouble()));
    @Override public Type<ScaledFireballPayload> type() { return TYPE; }
}
