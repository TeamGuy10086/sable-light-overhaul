package dev.sablelightoverhaul;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Optional extension, never appends bytes to either existing styled-impact wire format. */
public record GeometryImpactPayload(ScaledFireballPayload impact,double geometryCountScale) implements CustomPacketPayload {
    public GeometryImpactPayload {
        if(impact==null||!Double.isFinite(geometryCountScale)||geometryCountScale<0||geometryCountScale>1)
            throw new IllegalArgumentException("geometry impact scale");
    }
    public static final Type<GeometryImpactPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(SableLightOverhaul.ID,"geometry_blast_impact_v1"));
    public static final StreamCodec<RegistryFriendlyByteBuf,GeometryImpactPayload> CODEC=StreamCodec.of(
        (buf,p)->{ScaledFireballPayload.CODEC.encode(buf,p.impact);buf.writeDouble(p.geometryCountScale);},
        buf->new GeometryImpactPayload(ScaledFireballPayload.CODEC.decode(buf),buf.readDouble()));
    @Override public Type<GeometryImpactPayload> type(){return TYPE;}
}
