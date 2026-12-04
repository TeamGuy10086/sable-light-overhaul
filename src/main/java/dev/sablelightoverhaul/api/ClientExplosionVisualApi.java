package dev.sablelightoverhaul.api;

import dev.sablelightoverhaul.client.ClientAirburstVisuals;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/** Explicit client-only AIR explosion visuals. No damage, sound, gameplay event or network traffic. */
public final class ClientExplosionVisualApi {
    public static final int VERSION=1;
    private ClientExplosionVisualApi(){}
    /** CLIENT THREAD. Power is (0,48], including values below CBC's automatic threshold of 6.
     * Flags can suppress this event's geometry and sparks, never override the user's global settings.
     * True claims the event (also duplicate/disabled/budget/distance); false permits one native fallback.
     * Use a session-scoped projectile ID and share it between IMPACT/DETONATED callbacks. */
    public static boolean airburst(ClientLevel level,Object stableEventId,Vec3 origin,float power,
                                   boolean geometryFragments,boolean sparkStreaks){
        if(stableEventId==null||origin==null||!Double.isFinite(origin.lengthSqr())||!Float.isFinite(power)||power<=0||power>48)
            throw new IllegalArgumentException("client airburst event");
        return ClientAirburstVisuals.spawn(level,stableEventId,origin,power,geometryFragments,sparkStreaks);
    }
}
