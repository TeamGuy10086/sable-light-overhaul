package dev.sablelightoverhaul.api;

import dev.sablelightoverhaul.ExplosionVisualStyles;
import net.minecraft.world.level.Explosion;

/** Optional cosmetic override for one existing server explosion. Never creates an explosion. */
public final class ServerExplosionVisualApi {
    public static final int VERSION = 3;
    private ServerExplosionVisualApi() {}

    /** SERVER THREAD, before handleCustomExplosion/explode. True binds this instance only.
     * Caller must omit its separate client airburst cue after a successful claim.
     * Ground column multipliers compose with player settings; AIR/HULL/BURIED retain their shape.
     * Existing automatic eligibility thresholds and all global effect switches remain in force.
     * Older clients use the existing impact packet without the column multipliers; no-SLO clients
     * retain the original CBC fallback. Does not change damage, destruction, sound or packet radius.
     */
    public static boolean override(Explosion explosion, float visualPower,
                                   double groundColumnHeightScale, double groundColumnAngleScale) {
        return override(explosion,visualPower,groundColumnHeightScale,groundColumnAngleScale,1);
    }

    public static boolean override(Explosion explosion, float visualPower, double groundColumnHeightScale,
                                   double groundColumnAngleScale, double fireballScale) {
        return override(explosion,visualPower,groundColumnHeightScale,groundColumnAngleScale,fireballScale,1);
    }

    /** geometryCountScale is [0,1], applied only to this event's final geometry count.
     * It never raises existing budgets or changes fireball/smoke/dust/spark parameters.
     * Older clients without geometry_blast_impact_v1 retain their existing geometry count.
     */
    public static boolean override(Explosion explosion, float visualPower, double groundColumnHeightScale,
                                   double groundColumnAngleScale, double fireballScale, double geometryCountScale) {
        return ExplosionVisualStyles.bind(explosion,
            new ExplosionVisualStyles.Style(visualPower, groundColumnHeightScale, groundColumnAngleScale,fireballScale,geometryCountScale));
    }
}
