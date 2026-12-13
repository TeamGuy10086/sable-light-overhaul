package dev.sablelightoverhaul.api;

import dev.sablelightoverhaul.client.ThermalVision;

/** Render/client thread only. A local view switch, never a world or player capability. */
public final class ClientThermalApi {
    public static final int VERSION = 3;
    private ClientThermalApi() {}
    public static boolean enabled() { return ThermalVision.enabled(); }
    public static void setEnabled(boolean enabled) { ThermalVision.setEnabled(enabled); }
    /** Submit once per main-camera AFTER_PARTICLES, before AFTER_LEVEL. Endpoints are already interpolated world positions.
     * True claims the thermal addition, including budget clipping; false means inactive, wrong world or invalid geometry.
     * Does not replace normal scene drawing. Equal IDs overwrite within this render window; nothing persists afterward. */
    public static boolean submitLine(net.minecraft.client.multiplayer.ClientLevel level,Object segmentId,
            net.minecraft.world.phys.Vec3 start,net.minecraft.world.phys.Vec3 end,float fullWidth,float temperature) {
        com.mojang.blaze3d.systems.RenderSystem.assertOnRenderThread();
        if(!enabled() || level==null || level!=net.minecraft.client.Minecraft.getInstance().level)return false;
        return dev.sablelightoverhaul.client.ThermalLines.offer(segmentId,start,end,fullWidth,temperature);
    }
    public static boolean toggle() { setEnabled(!enabled()); return enabled(); }
    /** Opt-in same-frame WORLD colour draw, after Iris final and before GUI. Render thread only.
     * Snapshot the producer's camera-relative geometry/matrices; keep its original depth/state policy.
     * True owns this frame's drawing (equal key replaces); false means draw immediately as before.
     * Wrong world/window, inactive thermal, invalid arguments or a full 256-key queue returns false.
     * No callback is retained beyond this world render; never submit a callback from a callback.
     */
    public static boolean afterWorld(net.minecraft.client.multiplayer.ClientLevel level,Object stableKey,Runnable draw){
        com.mojang.blaze3d.systems.RenderSystem.assertOnRenderThread();
        return dev.sablelightoverhaul.client.ThermalColourPass.offer(level,stableKey,draw);
    }
}
