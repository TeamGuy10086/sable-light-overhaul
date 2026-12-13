package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalDirect;
import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=ShaderInstance.class,priority=900)
abstract class ThermalShaderApplyMixin {
 @Inject(method="apply",at=@At("RETURN"),order=2000)private void slo$apply(CallbackInfo ci){if(dev.sablelightoverhaul.client.ThermalVision.enabled()){int id=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL20.GL_CURRENT_PROGRAM);if(((ShaderInstance)(Object)this).getName().endsWith("clouds"))ThermalDirect.bindWorldProgram(id);else ThermalDirect.bind(id);}}
}
