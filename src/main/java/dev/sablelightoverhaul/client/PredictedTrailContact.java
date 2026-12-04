package dev.sablelightoverhaul.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** A short visual hold only. No world loading, projectile removal or impact effects. */
public final class PredictedTrailContact {
    private PredictedTrailContact() {}

    public static double fraction(ClientLevel level, Vec3 from, Vec3 to) {
        double distance = from.distanceToSqr(to);
        if (distance < 1e-8 || distance > 128 * 128) return 1;
        int minX = SectionPos.blockToSectionCoord(Math.min(from.x, to.x));
        int maxX = SectionPos.blockToSectionCoord(Math.max(from.x, to.x));
        int minZ = SectionPos.blockToSectionCoord(Math.min(from.z, to.z));
        int maxZ = SectionPos.blockToSectionCoord(Math.max(from.z, to.z));
        for (int x = minX; x <= maxX; x++)
            for (int z = minZ; z <= maxZ; z++)
                if (!level.hasChunk(x, z)) return 1;
        var context = new ClipContext(from, to, ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE, CollisionContext.empty());
        if (net.neoforged.fml.ModList.get().isLoaded("sable")
            && !dev.sablelightoverhaul.lighting.SableGroundClip.terrainOnly(context)) return 1;
        var hit = level.clip(context);
        return hit.getType() == HitResult.Type.MISS ? 1 : Math.clamp(
            Math.sqrt(from.distanceToSqr(hit.getLocation()) / distance), 0, 1);
    }
}
