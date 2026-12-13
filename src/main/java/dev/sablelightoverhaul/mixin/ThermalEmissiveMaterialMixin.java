package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.*;
import dev.engine_room.flywheel.api.material.Material;
import org.spongepowered.asm.mixin.*;import org.spongepowered.asm.mixin.injection.*;import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import static org.lwjgl.opengl.GL20.*;
@Pseudo @Mixin(targets="dev.djefrey.colorwheel.compile.ClrwlProgram",remap=false)
public abstract class ThermalEmissiveMaterialMixin {
 @Unique private int slo784$location=-2;
 @Unique private int slo789$mode=-2;
 @Unique private boolean slo789$logged;
 @Inject(method="postLink",at=@At("RETURN"),require=0)private void reset(CallbackInfo ci){slo784$location=-2;slo789$mode=-2;slo789$logged=false;}
 @Inject(method="setClrwlCommonUniforms",at=@At("RETURN"),require=0)
 private void heat(Material material,@Coerce Object blend,@Coerce Object phase,CallbackInfo ci){
  if(!ThermalVision.enabled())return;
  int id=((dev.engine_room.flywheel.backend.gl.shader.GlProgram)(Object)this).handle();
  if(IrisCompat.thermalForwardPack()){
   if(slo789$mode==-2)slo789$mode=glGetUniformLocation(id,"sloThermalMode");
   if(slo789$mode>=0)ThermalHeatMaterial.mode(id,slo789$mode,1);
   if(Boolean.getBoolean("slo.thermal789.diagnostics")&&!slo789$logged){slo789$logged=true;com.mojang.logging.LogUtils.getLogger().info("THERMAL789 CW MATERIAL program={} modeLoc={} instancedLoc={} texture={}",id,slo789$mode,glGetUniformLocation(id,"sloThermalInstanced"),material.texture());}
  }
  if(slo784$location==-2)slo784$location=glGetUniformLocation(id,"sloThermalInstanced");
  if(slo784$location>=0)ThermalHeatMaterial.upload(id,slo784$location,(!material.useLight()&&material.texture().getNamespace().equals("wolfsmobs"))?2:1);
 }
}
