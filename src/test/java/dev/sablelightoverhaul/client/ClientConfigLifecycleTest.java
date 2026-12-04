package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.LightingMode;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClientConfigLifecycleTest {
    @Test void firstTickAndEffectsDoNotReadUnloadedClientConfiguration()throws Exception{
        var loaded=ModConfigSpec.class.getDeclaredField("loadedConfig");loaded.setAccessible(true);
        var mode=ClientFlashes.class.getDeclaredField("effective");mode.setAccessible(true);
        Object previous=loaded.get(MuzzleClientConfig.SPEC),oldMode=mode.get(null);
        try{
            loaded.set(MuzzleClientConfig.SPEC,null);mode.set(null,LightingMode.Advanced);
            assertFalse(MuzzleClientConfig.SPEC.isLoaded());
            assertThrows(IllegalStateException.class,()->MuzzleClientConfig.MODE.getRaw());
            assertDoesNotThrow(()->ClientFlashes.tick(null));
            assertFalse(ClientFlashes.effectsEnabled());
            assertFalse(ClientFlashes.prepareEffects(null));
        }finally{loaded.set(MuzzleClientConfig.SPEC,previous);mode.set(null,oldMode);}
    }
}
