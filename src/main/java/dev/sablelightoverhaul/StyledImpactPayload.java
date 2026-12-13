package dev.sablelightoverhaul;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** New optional channel: never append fields to the old impact codec. */
public record StyledImpactPayload(BlastPreviewPayload visual, double groundHeight, double groundAngle)
        implements CustomPacketPayload {
    public StyledImpactPayload {
        new ExplosionVisualStyles.Style(visual.power(), groundHeight, groundAngle);
        if (!Double.isFinite(visual.origin().lengthSqr()) || !Double.isFinite(visual.direction().lengthSqr()))
            throw new IllegalArgumentException("impact coordinates");
    }
    public static final Type<StyledImpactPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(SableLightOverhaul.ID, "styled_blast_impact_v1"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StyledImpactPayload> CODEC = StreamCodec.of(
        (buf, p) -> { BlastPreviewPayload.CODEC.encode(buf, p.visual); buf.writeDouble(p.groundHeight); buf.writeDouble(p.groundAngle); },
        buf -> new StyledImpactPayload(BlastPreviewPayload.CODEC.decode(buf), buf.readDouble(), buf.readDouble()));
    static int delivery(boolean hasStyle, boolean styledChannel, boolean legacyChannel) {
        return hasStyle && styledChannel ? 2 : legacyChannel ? 1 : 0;
    }
    @Override public Type<StyledImpactPayload> type() { return TYPE; }
}
