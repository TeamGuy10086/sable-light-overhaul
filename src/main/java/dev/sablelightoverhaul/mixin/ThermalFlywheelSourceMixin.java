package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalShaderTransform;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets="dev.engine_room.flywheel.backend.glsl.ShaderSources$SourceFinder",remap=false)
abstract class ThermalFlywheelSourceMixin {
 @ModifyArg(method="readResource",at=@At(value="INVOKE",target="Ldev/engine_room/flywheel/backend/glsl/SourceFile;parse(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;Ljava/lang/String;)Ldev/engine_room/flywheel/backend/glsl/LoadResult;"),index=2,require=0)
 private String slo$source(String source){return ThermalShaderTransform.flywheel(source);}
}
