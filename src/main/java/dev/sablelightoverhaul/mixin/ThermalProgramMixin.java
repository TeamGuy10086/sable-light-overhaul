package dev.sablelightoverhaul.mixin;
import com.mojang.blaze3d.shaders.Program;
import dev.sablelightoverhaul.client.ThermalShaderTransform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import java.io.*;
import java.nio.charset.StandardCharsets;
@Mixin(Program.class)
abstract class ThermalProgramMixin {
 @ModifyVariable(method="compileShaderInternal",at=@At("HEAD"),argsOnly=true)
 private static InputStream slo$thermalSource(InputStream stream,Program.Type type,String name,InputStream original,String sourceName,com.mojang.blaze3d.preprocessor.GlslPreprocessor preprocessor)throws IOException{
  if(type!=Program.Type.FRAGMENT)return stream;
  return new ByteArrayInputStream(ThermalShaderTransform.nativeFragment(name,new String(stream.readAllBytes(),StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8));
 }
}
