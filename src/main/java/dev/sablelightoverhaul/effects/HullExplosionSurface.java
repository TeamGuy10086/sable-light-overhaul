package dev.sablelightoverhaul.effects;

import dev.sablelightoverhaul.lighting.SourceAnchor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Contact-sized probe before explosion destruction; never treats a body's bounding box as solid hull. */
final class HullExplosionSurface {
    private HullExplosionSurface() {}
    static Vec3 normal(ServerLevel level, Vec3 center) {
        if (!ModList.get().isLoaded("sable")) return null;
        return closestNormal(center, end -> {
            var hit = level.clip(new ClipContext(center, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, (net.minecraft.world.entity.Entity)null));
            if (hit.getType()!=HitResult.Type.BLOCK) return null;
            var anchor = SourceAnchor.capture(level,hit.getBlockPos());
            if (anchor.ship()==null) return null;
            var local = hit.getLocation();
            var world = anchor.world(level,hit.getBlockPos(),local);
            var tip = anchor.world(level,hit.getBlockPos(),local.add(Vec3.atLowerCornerOf(hit.getDirection().getNormal())));
            return world==null || tip==null ? null : new Contact(world,tip.subtract(world).normalize());
        });
    }

    record Contact(Vec3 worldPoint, Vec3 worldNormal) {}
    static Vec3 closestNormal(Vec3 center, java.util.function.Function<Vec3,Contact> probe) {
        double nearest = Double.POSITIVE_INFINITY;
        Vec3 result = null;
        for (int x=-1;x<=1;x++) for (int y=-1;y<=1;y++) for (int z=-1;z<=1;z++) {
            if (x==0 && y==0 && z==0) continue;
            var end = center.add(new Vec3(x,y,z).normalize().scale(.75));
            var contact = probe.apply(end);
            if (contact==null) continue;
            double distance = contact.worldPoint.distanceToSqr(center);
            if (distance <= .75*.75+1e-6 && distance < nearest) {
                nearest=distance;
                result=contact.worldNormal;
            }
        }
        return result;
    }
}
