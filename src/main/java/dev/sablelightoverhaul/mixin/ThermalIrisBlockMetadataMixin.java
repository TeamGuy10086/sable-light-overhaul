package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalTerrainMetadata;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo @Mixin(targets="net.irisshaders.iris.vertices.sodium.terrain.XHFPTerrainVertex",remap=false)
abstract class ThermalIrisBlockMetadataMixin {
 @ModifyArg(method="write",at=@At(value="INVOKE",target="Lnet/irisshaders/iris/vertices/MemoryAccess;setByte(JB)V"),index=1,require=0)
 private byte slo$emissiveQuad(byte emission){return (byte)Math.max(emission,ThermalTerrainMetadata.current());}
}
