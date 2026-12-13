package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalDirect;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="foundry.veil.impl.client.render.shader.program.ShaderProgramImpl",remap=false)
abstract class ThermalVeilBindMixin {
 @Inject(method="bind",at=@At("RETURN"),require=0)private void slo$bind(CallbackInfo ci){if(dev.sablelightoverhaul.client.ThermalVision.enabled())ThermalDirect.bind(org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL20.GL_CURRENT_PROGRAM));}
}
