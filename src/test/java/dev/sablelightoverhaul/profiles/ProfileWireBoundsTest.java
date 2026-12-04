package dev.sablelightoverhaul.profiles;

import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProfileWireBoundsTest {
    @Test void declaredStringLengthCannotAllocateBeyondRemainingPacket() {
        for (int length : new int[]{-1, 1, Integer.MAX_VALUE}) {
            var buf = Unpooled.buffer();
            try {
                buf.writeInt(length);
                assertThrows(IllegalArgumentException.class, () -> ProfileWire.SOURCE_KEY.decode(buf));
            } finally { buf.release(); }
        }
    }
}
