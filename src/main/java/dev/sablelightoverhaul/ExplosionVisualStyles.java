package dev.sablelightoverhaul;

import dev.sablelightoverhaul.api.EffectApi;
import java.util.WeakHashMap;
import net.minecraft.world.level.Explosion;

/** Weak, bounded instance bindings; no location/time matching and no global visual preset. */
public final class ExplosionVisualStyles {
    public record Style(float power, double groundHeight, double groundAngle, double fireballScale, double geometryCountScale) {
        public Style(float power, double groundHeight, double groundAngle) { this(power, groundHeight, groundAngle, 1, 1); }
        public Style(float power, double groundHeight, double groundAngle, double fireballScale) { this(power, groundHeight, groundAngle, fireballScale, 1); }
        public Style {
            if (!Float.isFinite(power) || power <= 0 || power > 48
                || !Double.isFinite(groundHeight) || groundHeight <= 0 || groundHeight > 8
                || !Double.isFinite(fireballScale) || fireballScale <= 0 || fireballScale > 8
                || !Double.isFinite(geometryCountScale) || geometryCountScale < 0 || geometryCountScale > 1
                || !Double.isFinite(groundAngle) || groundAngle <= 0 || groundAngle > 4)
                throw new IllegalArgumentException("explosion visual style");
        }
    }
    private static final WeakHashMap<Explosion, Style> PENDING = new WeakHashMap<>();
    private record Dispatch(EffectApi.ImpactEvent event, Style style) {}
    private static final ThreadLocal<Dispatch> CURRENT = new ThreadLocal<>();
    private ExplosionVisualStyles() {}

    public static synchronized boolean bind(Explosion explosion, Style style) {
        if (explosion == null) throw new IllegalArgumentException("explosion");
        if (!PENDING.containsKey(explosion) && PENDING.size() >= 4096) return false;
        PENDING.put(explosion, style);
        return true;
    }
    static synchronized Style take(Explosion explosion) { return PENDING.remove(explosion); }

    /** Keep the public impact event authoritative; only SLO's own visual listeners read this scope. */
    static void dispatch(EffectApi.ImpactEvent event, Style style, Runnable action) {
        Dispatch previous = CURRENT.get();
        CURRENT.set(new Dispatch(event, style));
        try { action.run(); }
        finally { if (previous == null) CURRENT.remove(); else CURRENT.set(previous); }
    }
    public static float visualPower(EffectApi.ImpactEvent event) {
        Dispatch current = CURRENT.get();
        return current != null && current.event == event && current.style != null
            ? current.style.power : event.yield();
    }
    public static float[] visualReach(EffectApi.ImpactEvent event) {
        float power = visualPower(event);
        if (power == event.yield() || event.yield() <= 0) return event.reach();
        float[] result = event.reach().clone();
        for (int i = 0; i < result.length; i++) result[i] *= power / event.yield();
        return result;
    }
}
