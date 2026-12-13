package dev.sablelightoverhaul.mixin;
@org.spongepowered.asm.mixin.Mixin(targets="net.minecraft.client.renderer.RenderType$CompositeState")
public interface ThermalCompositeAccessor { @org.spongepowered.asm.mixin.gen.Accessor("textureState") net.minecraft.client.renderer.RenderStateShard.EmptyTextureStateShard slo$thermalTexture(); }
