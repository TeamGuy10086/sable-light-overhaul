package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalDirect;
import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="dev.ryanhcode.sable.sublevel.render.dispatcher.VanillaSubLevelRenderDispatcher",remap=false)
abstract class ThermalSableDrawMixin {
 @Inject(method="setupDynamicEffects",at=@At("RETURN"),require=0)
 private static void slo$body(ShaderInstance shader,boolean on,boolean upload,CallbackInfo ci){ThermalDirect.body(shader,on);}
}
