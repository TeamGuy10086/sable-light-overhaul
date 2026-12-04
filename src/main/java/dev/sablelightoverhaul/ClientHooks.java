package dev.sablelightoverhaul;

import dev.sablelightoverhaul.compat.MediumCannonCompat;
import net.minecraft.world.entity.Entity;

/** Client-owned held-light settings. Projectile facts never depend on a client callback. */
public final class ClientHooks {
    @FunctionalInterface
    public interface HeldLight {
        double number(int index);
    }

    /** Retained for source/binary compatibility with the previous install signature. */
    @Deprecated
    @FunctionalInterface
    public interface TrailQuery {
        boolean test(Entity entity);
    }

    private static volatile HeldLight heldLight = index -> 0.0;
    private ClientHooks() {}

    public static void install(HeldLight lights) {
        heldLight = lights;
    }

    /** Projectile arguments no longer install client-owned answers to server-side questions. */
    @Deprecated
    public static void install(HeldLight lights, TrailQuery shells, TrailQuery ground, TrailQuery tracers) {
        install(lights);
    }

    public static double heldLight(int index) {
        return heldLight.number(index);
    }

    @Deprecated
    public static boolean shellType(Entity entity) { return MediumCannonCompat.shellType(entity); }
    @Deprecated
    public static boolean inGround(Entity entity) { return MediumCannonCompat.inGround(entity); }
    @Deprecated
    public static boolean tracer(Entity entity) { return MediumCannonCompat.tracer(entity); }
}
