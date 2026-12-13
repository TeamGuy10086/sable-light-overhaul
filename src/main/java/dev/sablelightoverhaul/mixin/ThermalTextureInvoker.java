package dev.sablelightoverhaul.mixin;
@org.spongepowered.asm.mixin.Mixin(targets="net.minecraft.client.renderer.RenderStateShard$EmptyTextureStateShard")
public interface ThermalTextureInvoker { @org.spongepowered.asm.mixin.gen.Invoker("cutoutTexture") java.util.Optional<net.minecraft.resources.ResourceLocation> slo$thermalTextureId(); }
