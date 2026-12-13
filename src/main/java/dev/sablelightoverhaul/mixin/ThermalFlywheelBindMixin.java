package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalDirect;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="dev.engine_room.flywheel.backend.gl.shader.GlProgram",remap=false)
abstract class ThermalFlywheelBindMixin {
 @Unique private boolean slo$known;
 @Inject(method="bind",at=@At("RETURN"),require=0)private void slo$bind(CallbackInfo ci){int id=((dev.engine_room.flywheel.backend.gl.shader.GlProgram)(Object)this).handle();if(!slo$known){ThermalDirect.invalidate(id);slo$known=true;}ThermalDirect.bind(id);}
}
