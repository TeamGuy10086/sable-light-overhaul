package dev.sablelightoverhaul;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BlastBlockCountTest {
    @Test void countsAreTaggedAndLimitedToAirAndHull() {
        for(var k:BlastPreviewPayload.Kind.values()) {
            boolean accepts=k==BlastPreviewPayload.Kind.AIR || k==BlastPreviewPayload.Kind.HULL;
            for(int n:new int[]{-1,0,1,4,32,200000}) {
                int code=BlastPreviewPayload.destruction(k,6,n);
                var b=new BlastPreviewPayload(ResourceLocation.parse("minecraft:overworld"),k,Vec3.ZERO,Vec3.ZERO,6,code);
                assertEquals(accepts?Math.clamp(n,0,65535):0,b.removedBlocks());
                if(k==BlastPreviewPayload.Kind.GROUND)assertEquals(BlastPreviewPayload.withDustHeight(0,6,n),code);
            }
        }
    }
}
