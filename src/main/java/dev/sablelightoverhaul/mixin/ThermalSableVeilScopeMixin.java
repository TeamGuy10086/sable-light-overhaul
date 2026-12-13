package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.SableHeatScope;
import org.spongepowered.asm.mixin.*;import org.spongepowered.asm.mixin.injection.*;import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets="foundry.veil.impl.client.render.shader.program.ShaderProgramImpl",remap=false)
public abstract class ThermalSableVeilScopeMixin {
 @Inject(method="bind",at=@At("RETURN"),order=2200,require=0)private void heat(CallbackInfo ci){SableHeatScope.bound();}
}
