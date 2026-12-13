package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalDirect;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="me.cortex.voxy.client.core.gl.shader.Shader",remap=false)
abstract class ThermalVoxyBindMixin {
 @Shadow @Final private int id;
 @Inject(method="<init>",at=@At("RETURN"),require=0)private void slo$new(CallbackInfo ci){ThermalDirect.invalidate(id);}
 @Inject(method="bind",at=@At("RETURN"),require=0)private void slo$bind(CallbackInfo ci){ThermalDirect.bindWorldProgram(id);}
}
