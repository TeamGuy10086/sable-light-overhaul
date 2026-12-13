package dev.sablelightoverhaul.mixin;

@org.spongepowered.asm.mixin.Mixin(net.minecraft.client.renderer.RenderStateShard.class)
public interface ThermalRenderStateAccessor {
    @org.spongepowered.asm.mixin.gen.Accessor("name") String slo$thermalName();
}
