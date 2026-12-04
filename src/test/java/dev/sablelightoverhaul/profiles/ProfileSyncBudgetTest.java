package dev.sablelightoverhaul.profiles;

import dev.sablelightoverhaul.ProfileTablePayload;
import io.netty.buffer.Unpooled;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProfileSyncBudgetTest {
    @Test void serverPushSatisfiesLoginRequestWithoutExtendingCooldownOnSpam() {
        var gate = new ProfileRequestGate(); var player = new Object();
        gate.sent(player, "overworld", 20);
        for (long tick = 20; tick < 120; tick++) assertFalse(gate.allow(player, "overworld", tick));
        assertTrue(gate.allow(player, "overworld", 120));
        assertFalse(gate.allow(player, "overworld", 120));
        assertTrue(gate.allow(player, "nether", 121));
        assertTrue(gate.allow(player, "nether", 0), "world clock reset must not lock requests out");
        assertTrue(gate.allow(new Object(), "nether", 0));
        gate.forget(player); assertTrue(gate.allow(player, "nether", 0));
    }

    @Test void snapshotsAndOversizedRejectionsAreSharedThenExpireOrInvalidate() {
        var cache = new ProfileSnapshotCache<Object, Object>(); var level = new Object();
        var calls = new AtomicInteger(); var first = new Object();
        assertSame(first, cache.get(level, 10, () -> { calls.incrementAndGet(); return first; }));
        for (int i = 0; i < 100; i++) assertSame(first, cache.get(level, 29, () -> { fail(); return null; }));
        assertNull(cache.get(level, 30, () -> { calls.incrementAndGet(); return null; }));
        assertNull(cache.get(level, 31, () -> { fail(); return first; }));
        cache.invalidate(level);
        assertSame(first, cache.get(level, 31, () -> { calls.incrementAndGet(); return first; }));
        assertEquals(3, calls.get());
    }

    @Test void boundedTableRoundTripsWithoutChangingSnapshotSemantics() {
        var key = new dev.sablelightoverhaul.api.EffectApi.SourceKey(net.minecraft.world.level.Level.OVERWORLD,
            new java.util.UUID(17, 23), new net.minecraft.core.BlockPos(-12, 70, 36),
            net.minecraft.resources.ResourceLocation.parse("sablelightoverhaul:test_shot"), "炮一");
        var row = new ProfileTablePayload.Cannon(key, key.typeId(), Map.of("size", 2.0));
        var payload = new ProfileTablePayload(List.of(row), Map.of("muzzle.size", 1.5), true, Map.of("mount", "cannon"));
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            ProfileTablePayload.CODEC.encode(buf, payload);
            assertEquals(payload.encodedSize(), buf.readableBytes());
            assertEquals(payload, ProfileTablePayload.CODEC.decode(buf)); assertEquals(0, buf.readableBytes());
        } finally { buf.release(); }
    }

    @Test void oversizeTableIsRejectedBeforeAnyPartialOutputIsPublished() {
        var values = new LinkedHashMap<String, Double>();
        for (int i = 0; i < 4096; i++) values.put("x".repeat(300) + i, 1.0);
        var payload = new ProfileTablePayload(List.of(), values, true, Map.of());
        assertThrows(IllegalArgumentException.class, payload::encodedSize);
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            assertThrows(IllegalArgumentException.class, () -> ProfileTablePayload.CODEC.encode(buf, payload));
            assertEquals(0, buf.writerIndex(), "a failed full snapshot must not be partially encoded");
        } finally { buf.release(); }
    }

    @Test void invalidWireCountsAndOversizedInputFailBeforeAllocation() {
        for (int count : new int[]{-1, ProfileTablePayload.MAX_ENTRIES + 1}) {
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                buf.writeBoolean(true); buf.writeVarInt(count);
                assertThrows(IllegalArgumentException.class, () -> ProfileTablePayload.CODEC.decode(buf));
            } finally { buf.release(); }
        }
        var huge = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            huge.writeZero(ProfileTablePayload.MAX_BYTES + 1);
            assertThrows(IllegalArgumentException.class, () -> ProfileTablePayload.CODEC.decode(huge));
        } finally { huge.release(); }
    }
}
