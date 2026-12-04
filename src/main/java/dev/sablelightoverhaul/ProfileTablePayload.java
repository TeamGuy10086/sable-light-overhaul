package dev.sablelightoverhaul;

import dev.sablelightoverhaul.api.EffectApi;
import dev.sablelightoverhaul.profiles.ProfileWire;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The whole per-cannon table, sent to one client on request.
 *
 * <p>One message rather than a stream of them, because the point is to stop sending: a client asks once when
 * it joins and then hears only about changes. The catalogue itself is not carried -- both sides derive it from
 * the same code -- so this is the presets the server owns plus every cannon's stored values.
 *
 * <p>Presets for the systems the client owns are deliberately absent: those are configured on the client, so
 * the client already has them and sending them would let a server overwrite a player's own settings.
 */
public record ProfileTablePayload(List<Cannon> cannons, Map<String, Double> presets, boolean full, Map<String, String> mounts) implements CustomPacketPayload {
    /**
     * @param full true for the answer to a request, which replaces what the client holds; false for the
     *             announcement after a page closes, which only updates the cannons it names. Merging a full
     *             table would keep cannons the server has since forgotten, and keep them silently.
     */
    /** One cannon's stored values, for one kind of shot. */
    public record Cannon(EffectApi.SourceKey key, ResourceLocation kind, Map<String, Double> values) {}

    public static final Type<ProfileTablePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SableLightOverhaul.ID, "profile_table"));

    public static final int MAX_BYTES = 512 * 1024;
    public static final int MAX_ENTRIES = 4096;

    private static int count(int value) {
        if (value < 0 || value > MAX_ENTRIES) throw new IllegalArgumentException("Invalid profile table count: " + value);
        return value;
    }

    private static final StreamCodec<RegistryFriendlyByteBuf, ProfileTablePayload> RAW_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeBoolean(payload.full());
                // Which mount carries which cannon: one entry per cannon that has fired, sent with every table so
                // that it heals itself rather than needing invalidation rules of its own.
                buf.writeVarInt(count(payload.mounts().size()));
                payload.mounts().forEach((mount, cannon) -> { buf.writeUtf(mount); buf.writeUtf(cannon); });
                buf.writeVarInt(count(payload.presets().size()));
                payload.presets().forEach((name, value) -> { buf.writeUtf(name); buf.writeDouble(value); });
                buf.writeVarInt(count(payload.cannons().size()));
                for (var cannon : payload.cannons()) {
                    ProfileWire.SOURCE_KEY.encode(buf, cannon.key());
                    buf.writeResourceLocation(cannon.kind());
                    buf.writeVarInt(count(cannon.values().size()));
                    cannon.values().forEach((name, value) -> { buf.writeUtf(name); buf.writeDouble(value); });
                }
            },
            buf -> {
                boolean full = buf.readBoolean();
                int mountCount = count(buf.readVarInt());
                var mounts = new LinkedHashMap<String, String>();
                for (int i = 0; i < mountCount; i++) mounts.put(buf.readUtf(), buf.readUtf());
                int presetCount = count(buf.readVarInt());
                var presets = new LinkedHashMap<String, Double>();
                for (int i = 0; i < presetCount; i++) presets.put(buf.readUtf(), buf.readDouble());
                int cannonCount = count(buf.readVarInt());
                var cannons = new ArrayList<Cannon>(cannonCount);
                for (int i = 0; i < cannonCount; i++) {
                    var key = ProfileWire.SOURCE_KEY.decode(buf);
                    var kind = buf.readResourceLocation();
                    int valueCount = count(buf.readVarInt());
                    var values = new LinkedHashMap<String, Double>();
                    for (int v = 0; v < valueCount; v++) values.put(buf.readUtf(), buf.readDouble());
                    cannons.add(new Cannon(key, kind, Map.copyOf(values)));
                }
                return new ProfileTablePayload(List.copyOf(cannons), Map.copyOf(presets), full, Map.copyOf(mounts));
            });

    /** Validate using a bounded buffer before scheduling a network send. */
    public int encodedSize() {
        var buf = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(256, MAX_BYTES), net.minecraft.core.RegistryAccess.EMPTY);
        try {
            RAW_CODEC.encode(buf, this);
            return buf.writerIndex();
        } catch (IndexOutOfBoundsException tooLarge) {
            throw new IllegalArgumentException("Profile table exceeds " + MAX_BYTES + " bytes", tooLarge);
        } finally { buf.release(); }
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, ProfileTablePayload> CODEC = StreamCodec.of(
        (out, payload) -> {
            var bounded = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(256, MAX_BYTES), out.registryAccess());
            try {
                RAW_CODEC.encode(bounded, payload);
                out.writeBytes(bounded);
            } catch (IndexOutOfBoundsException tooLarge) {
                throw new IllegalArgumentException("Profile table exceeds " + MAX_BYTES + " bytes", tooLarge);
            } finally { bounded.release(); }
        }, in -> {
            if (in.readableBytes() > MAX_BYTES) throw new IllegalArgumentException("Profile table exceeds byte budget");
            return RAW_CODEC.decode(in);
        });

    @Override public Type<ProfileTablePayload> type() { return TYPE; }
}
