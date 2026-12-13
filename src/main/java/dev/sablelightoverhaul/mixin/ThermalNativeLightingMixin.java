package dev.sablelightoverhaul.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets="dev.sablelightoverhaul.client.GpuLightRenderer",remap=false)
abstract class ThermalNativeLightingMixin {
 @Inject(method="render",at=@At("HEAD"),cancellable=true,require=1)
 private static void slo$noVisibleLight(org.joml.Matrix4f projection,org.joml.Matrix4f view,net.minecraft.client.Camera camera,CallbackInfo ci){if(dev.sablelightoverhaul.client.ThermalVision.enabled())ci.cancel();}
}
