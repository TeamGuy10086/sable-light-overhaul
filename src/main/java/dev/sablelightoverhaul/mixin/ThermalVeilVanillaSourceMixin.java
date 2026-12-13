package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalShaderTransform;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets="foundry.veil.impl.client.render.shader.processor.VanillaShaderProcessor",remap=false)
abstract class ThermalVeilVanillaSourceMixin {
 @Inject(method="modify",at=@At("RETURN"),cancellable=true,require=0)
 private static void slo$source(java.util.Map<String,Object> data,String name,net.minecraft.resources.ResourceLocation id,com.mojang.blaze3d.vertex.VertexFormat format,int buffers,int type,String source,org.lwjgl.opengl.GLCapabilities caps,CallbackInfoReturnable<String> cir){
  if(type==org.lwjgl.opengl.GL20.GL_FRAGMENT_SHADER)cir.setReturnValue(ThermalShaderTransform.nativeFragment(name,cir.getReturnValue()));
 }
}
