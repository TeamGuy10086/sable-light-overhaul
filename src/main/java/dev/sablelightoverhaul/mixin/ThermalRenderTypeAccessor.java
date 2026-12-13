package dev.sablelightoverhaul.mixin;
@org.spongepowered.asm.mixin.Mixin(targets="net.minecraft.client.renderer.RenderType$CompositeRenderType")
public interface ThermalRenderTypeAccessor { @org.spongepowered.asm.mixin.gen.Accessor("state") net.minecraft.client.renderer.RenderType.CompositeState slo$thermalState(); }
