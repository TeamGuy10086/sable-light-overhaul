package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalDirect;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.DeltaTracker;
import dev.sablelightoverhaul.client.ThermalColourPass;
@Mixin(GameRenderer.class)
abstract class ThermalWorldMixin{
 @Inject(method="renderLevel",at=@At("HEAD"))private void slo$begin(CallbackInfo ci){ThermalDirect.beginWorld();ThermalColourPass.beginWorld();}
 @Inject(method="renderLevel",at=@At("RETURN"))private void slo$end(CallbackInfo ci){ThermalDirect.endWorld();ThermalColourPass.endWorld();}
 @WrapOperation(method="render",require=1,allow=1,at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V"))
 private void slo$colourAfterWorld(GameRenderer renderer,DeltaTracker delta,Operation<Void> original){
  boolean completed=false;ThermalColourPass.beginFrame();
  try{original.call(renderer,delta);completed=true;}
  finally{
   ThermalDirect.endWorld();
   if(completed)ThermalColourPass.finishWorld();else ThermalColourPass.abortWorld();
  }
 }
}
