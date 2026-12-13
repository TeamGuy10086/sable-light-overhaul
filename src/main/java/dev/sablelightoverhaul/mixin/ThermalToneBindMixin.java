package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.*;
import org.spongepowered.asm.mixin.*;import org.spongepowered.asm.mixin.injection.*;import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=ThermalDirect.class,remap=false)
public abstract class ThermalToneBindMixin {
 @Inject(method="upload",at=@At("TAIL"))private static void tone(int program,int state,CallbackInfo ci){ThermalToneUniforms.bind(program);}
}
