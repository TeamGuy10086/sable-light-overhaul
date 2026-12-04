package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.compat.MediumCannonCompat;

/** Compatibility facade; authoritative projectile queries now live on the common side. */
public final class MediumCannonTrails {
    private MediumCannonTrails() {}
    public static boolean present() { return MediumCannonCompat.present(); }
    public static boolean shellType(Object entity) { return MediumCannonCompat.shellType(entity); }
    public static boolean tracer(Object entity) { return MediumCannonCompat.tracer(entity); }
    public static boolean inGround(Object entity) { return MediumCannonCompat.inGround(entity); }
}
