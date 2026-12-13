package dev.sablelightoverhaul.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.sablelightoverhaul.client.ThermalTerrainMetadata;
import net.caffeinemc.mods.sodium.client.render.frapi.render.AbstractBlockRenderContext;
import net.caffeinemc.mods.sodium.client.render.frapi.mesh.MutableQuadViewImpl;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.*;
@Pseudo @Mixin(targets="net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer",remap=false)
abstract class ThermalSodiumBlockMetadataMixin extends AbstractBlockRenderContext {
 @WrapMethod(method="renderModel")
 private void slo$blockHeat(BakedModel model,BlockState state,BlockPos pos,BlockPos origin,Operation<Void> original){
  int previous=ThermalTerrainMetadata.enter(state.getLightEmission(this.level,pos));
  try{original.call(model,state,pos,origin);}finally{ThermalTerrainMetadata.restore(previous);}
 }
 @WrapMethod(method="processQuad")
 private void slo$quadHeat(MutableQuadViewImpl quad,Operation<Void> original){
  int previous=ThermalTerrainMetadata.enter(quad.material().emissive()?15:ThermalTerrainMetadata.current());
  try{original.call(quad);}finally{ThermalTerrainMetadata.restore(previous);}
 }
}
