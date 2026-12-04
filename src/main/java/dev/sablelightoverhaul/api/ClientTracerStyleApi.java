package dev.sablelightoverhaul.api;

import dev.sablelightoverhaul.TracerSourcePolicy;
import dev.sablelightoverhaul.client.ClientTracerStyles;
import java.util.UUID;
import net.minecraft.client.multiplayer.ClientLevel;

/** Optional client-only styling for Healthbar external-autocannon math samples, not gameplay. */
public final class ClientTracerStyleApi {
    public static final int VERSION=2;
    private ClientTracerStyleApi(){}
    /** CLIENT THREAD. Repeated source declarations replace the style for future unlocked tracers.
     * Returns false outside the current world. Does not enlarge the legacy length budget. */
    public static boolean declareSource(ClientLevel level,UUID sourceBody,double maxLengthBlocks){
        TracerSourcePolicy.validate(sourceBody,maxLengthBlocks);
        return ClientTracerStyles.declare(level,sourceBody,maxLengthBlocks);
    }
    /** Hides the launch-proximal section without shifting the trajectory or its head. Known birth only. */
    public static boolean declareSource(ClientLevel level,UUID sourceBody,double maxLengthBlocks,double minimumTravel){
        TracerSourcePolicy.validate(sourceBody,maxLengthBlocks);TracerSourcePolicy.validateMinimum(minimumTravel);
        return ClientTracerStyles.declare(level,sourceBody,maxLengthBlocks,minimumTravel);
    }
    /** Does not remove caps already locked by in-flight tracers. */
    public static void clearSource(ClientLevel level,UUID sourceBody){
        if(sourceBody==null)throw new IllegalArgumentException("source UUID");
        ClientTracerStyles.clear(level,sourceBody);
    }
}
