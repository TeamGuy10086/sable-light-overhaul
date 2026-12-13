package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalShaderTransform;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets="net.caffeinemc.mods.sodium.client.gl.shader.ShaderLoader",remap=false)
abstract class ThermalSodiumSourceMixin {
 @Inject(method="getShaderSource",at=@At("RETURN"),cancellable=true,require=0)
 private static void slo$source(ResourceLocation id,CallbackInfoReturnable<String> cir){if(id.getPath().endsWith(".fsh"))cir.setReturnValue(ThermalShaderTransform.nativeFragment(id.toString(),cir.getReturnValue()));}
}
