package dev.sablelightoverhaul;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShellTrackPayloadBoundsTest {
    private static final ResourceLocation DIMENSION = ResourceLocation.parse("minecraft:overworld");

    @Test void boundarySnapshotsClampOnTheWireAndConsumeEveryEncodedByte() {
        for (int size : new int[]{4095, 4096, 4097}) {
            List<ShellTrackPayload.Shell> shells = new ArrayList<>();
            for (int i = 0; i < size; i++) shells.add(new ShellTrackPayload.Shell(i,
                -1000.25 + i, 80.5, 2000.75, -1001.25 + i, 80.25, 2000.5, 1, .25, .25,
                i % 2 == 0 ? new UUID(17, i) : null));
            var payload = new ShellTrackPayload(DIMENSION, shells);
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                ShellTrackPayload.CODEC.encode(buf, payload);
                buf.markReaderIndex();
                assertEquals(DIMENSION, buf.readResourceLocation());
                assertEquals(Math.min(size, ShellTrackPayload.LIMIT), buf.readVarInt());
                buf.resetReaderIndex();
                var decoded = ShellTrackPayload.CODEC.decode(buf);
                assertEquals(DIMENSION, decoded.dimension());
                assertEquals(shells.subList(0, Math.min(size, ShellTrackPayload.LIMIT)), decoded.shells());
                assertEquals(0, buf.readableBytes(), "excess rows must never be written past the declared count");
                assertEquals(size, shells.size(), "the caller's collection is unchanged");
            } finally { buf.release(); }
        }
    }

    @Test void emptySnapshotRoundTrips() {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            ShellTrackPayload.CODEC.encode(buf, new ShellTrackPayload(DIMENSION, List.of()));
            assertTrue(ShellTrackPayload.CODEC.decode(buf).shells().isEmpty());
            assertEquals(0, buf.readableBytes());
        } finally { buf.release(); }
    }

    @Test void invalidIncomingCountIsRejectedInsteadOfPartiallyDecoding() {
        for (int size : new int[]{-1, ShellTrackPayload.LIMIT + 1}) {
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                buf.writeResourceLocation(DIMENSION);
                buf.writeVarInt(size);
                assertThrows(IllegalArgumentException.class, () -> ShellTrackPayload.CODEC.decode(buf));
            } finally { buf.release(); }
        }
    }
}
