package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalDirect;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="dev.djefrey.colorwheel.compile.ClrwlProgram",remap=false)
abstract class ThermalColorwheelBindMixin {
 @Inject(method="bind",at=@At("RETURN"),require=0)private void slo$instanced(CallbackInfo ci){ThermalDirect.instanced(((dev.engine_room.flywheel.backend.gl.shader.GlProgram)(Object)this).handle());}
}
