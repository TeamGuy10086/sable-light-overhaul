package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalDirect;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="net.caffeinemc.mods.sodium.client.gl.shader.GlProgram",remap=false)
abstract class ThermalSodiumBindMixin {
 @Unique private boolean slo$known;
 @Inject(method="bind",at=@At("RETURN"),require=0)private void slo$bind(CallbackInfo ci){if(!dev.sablelightoverhaul.client.ThermalVision.enabled())return;int id=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL20.GL_CURRENT_PROGRAM);if(!slo$known){ThermalDirect.invalidate(id);slo$known=true;}ThermalDirect.bind(id);}
}
