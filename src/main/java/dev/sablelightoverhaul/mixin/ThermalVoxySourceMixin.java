package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalShaderTransform;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets="me.cortex.voxy.client.core.gl.shader.ShaderLoader",remap=false)
abstract class ThermalVoxySourceMixin {
 @Inject(method="parse",at=@At("RETURN"),cancellable=true,require=0)
 private static void slo$source(String id,CallbackInfoReturnable<String> cir){if(id.endsWith("post/blit_texture_depth_cutout.frag"))cir.setReturnValue(ThermalShaderTransform.voxy(cir.getReturnValue()));}
}
