package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalShaderTransform;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets="foundry.veil.impl.client.render.shader.compiler.DirectShaderCompiler",remap=false)
abstract class ThermalVeilSourceMixin {
 @ModifyExpressionValue(method="compile(ILfoundry/veil/api/client/render/shader/compiler/VeilShaderSource;)Lfoundry/veil/api/client/render/shader/compiler/CompiledShader;",at=@At(value="INVOKE",target="Lfoundry/veil/api/client/render/shader/compiler/VeilShaderSource;sourceCode()Ljava/lang/String;"),require=0)
 private String slo$source(String text,int type,@Coerce Object source){
  if(type!=org.lwjgl.opengl.GL20.GL_FRAGMENT_SHADER)return text;
  try{return ThermalShaderTransform.nativeFragment(String.valueOf(source.getClass().getMethod("sourceId").invoke(source)),text);}
  catch(ReflectiveOperationException ex){throw new IllegalStateException("Unsupported Veil shader source",ex);}
 }
}
