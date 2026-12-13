package dev.sablelightoverhaul.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.sablelightoverhaul.client.ThermalTerrainMetadata;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.TranslucentGeometryCollector;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.buffers.ChunkModelBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
import net.caffeinemc.mods.sodium.client.model.color.ColorProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.*;
@Pseudo @Mixin(targets="net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer",remap=false)
abstract class ThermalSodiumFluidMetadataMixin {
 @WrapMethod(method="render")
 private void slo$fluidHeat(LevelSlice level,BlockState state,FluidState fluid,BlockPos pos,BlockPos offset,TranslucentGeometryCollector collector,ChunkModelBuilder builder,Material material,ColorProvider<FluidState> colors,TextureAtlasSprite[] sprites,Operation<Void> original){
  int previous=ThermalTerrainMetadata.enter(state.getLightEmission(level,pos));
  try{original.call(level,state,fluid,pos,offset,collector,builder,material,colors,sprites);}finally{ThermalTerrainMetadata.restore(previous);}
 }
}
