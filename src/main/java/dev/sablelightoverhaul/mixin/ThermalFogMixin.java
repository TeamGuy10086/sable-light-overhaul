package dev.sablelightoverhaul.mixin;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.sablelightoverhaul.client.ThermalVision;
import dev.sablelightoverhaul.client.IrisCompat;
import net.minecraft.client.renderer.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** The uncovered sky starts with a framebuffer clear, so no terrain fragment adapter can color it. */
@Mixin(FogRenderer.class)
abstract class ThermalFogMixin {
 @Inject(method="setupColor",at=@At("RETURN"))
 private static void slo$coldClear(CallbackInfo ci){if(ThermalVision.enabled()&&!IrisCompat.shaderPackInUse()){float t=Math.clamp(.08f*dev.sablelightoverhaul.client.ThermalToneController.gain()+dev.sablelightoverhaul.client.ThermalToneController.bias(),0,1);RenderSystem.clearColor(t,t,t,0);}}
}
