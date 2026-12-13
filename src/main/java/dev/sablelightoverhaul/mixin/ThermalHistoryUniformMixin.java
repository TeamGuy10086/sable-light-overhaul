package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalPassBudget;
import net.irisshaders.iris.gl.uniform.*;
import net.irisshaders.iris.shaderpack.IdMap;
import net.irisshaders.iris.shaderpack.properties.PackDirectives;
import net.irisshaders.iris.uniforms.FrameUpdateNotifier;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="net.irisshaders.iris.uniforms.CommonUniforms",remap=false)
public abstract class ThermalHistoryUniformMixin {
 @Inject(method="addNonDynamicUniforms",at=@At("TAIL"),require=0)
 private static void slo784$history(UniformHolder h,IdMap ids,PackDirectives p,FrameUpdateNotifier n,CallbackInfo ci){h.uniform1i(UniformUpdateFrequency.PER_FRAME,"sloVoxyThermalMode",()->dev.sablelightoverhaul.client.ThermalVision.enabled()?1:0);h.uniform1f(UniformUpdateFrequency.PER_FRAME,"sloThermalGain",dev.sablelightoverhaul.client.ThermalToneController::gain);h.uniform1f(UniformUpdateFrequency.PER_FRAME,"sloThermalBias",dev.sablelightoverhaul.client.ThermalToneController::bias);h.uniform1i(UniformUpdateFrequency.PER_FRAME,"sloThermalHistoryReset",ThermalPassBudget::historyReset);}
}
