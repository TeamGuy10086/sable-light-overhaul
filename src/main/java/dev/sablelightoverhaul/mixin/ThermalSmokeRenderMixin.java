package dev.sablelightoverhaul.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(ParticleEngine.class)
abstract class ThermalSmokeRenderMixin {
 @WrapOperation(method="render(Lnet/minecraft/client/renderer/LightTexture;Lnet/minecraft/client/Camera;FLnet/minecraft/client/renderer/culling/Frustum;Ljava/util/function/Predicate;)V",at=@At(value="INVOKE",target="Lnet/minecraft/client/particle/Particle;render(Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/client/Camera;F)V"),require=0)
 private void slo$skipCold(Particle particle,VertexConsumer consumer,Camera camera,float partial,Operation<Void> original){
  if(!dev.sablelightoverhaul.client.ThermalSmokePolicy.hidden(particle,partial))original.call(particle,consumer,camera,partial);
 }
}
