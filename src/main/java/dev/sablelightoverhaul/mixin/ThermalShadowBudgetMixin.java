package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalPassBudget;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="net.irisshaders.iris.pipeline.IrisRenderingPipeline",remap=false)
public abstract class ThermalShadowBudgetMixin {
 @Inject(method="renderShadows",at=@At("HEAD"),cancellable=true,require=0)
 private void slo784$noShadow(CallbackInfo ci){if((ThermalPassBudget.active()||(dev.sablelightoverhaul.client.ThermalVision.enabled()&&dev.sablelightoverhaul.client.IrisCompat.thermalForwardPack()))){ThermalPassBudget.skippedShadows++;ci.cancel();}}
}
