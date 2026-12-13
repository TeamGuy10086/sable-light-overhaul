package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalTerrainMetadata;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo @Mixin(targets="net.caffeinemc.mods.sodium.client.render.chunk.vertex.builder.ChunkMeshBufferBuilder",remap=false)
abstract class ThermalSodiumMeshMetadataMixin {
 @ModifyVariable(method="push([Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/format/ChunkVertexEncoder$Vertex;I)V",at=@At("HEAD"),argsOnly=true)
 private int slo$packHeat(int material){return ThermalTerrainMetadata.pack(material);}
}
