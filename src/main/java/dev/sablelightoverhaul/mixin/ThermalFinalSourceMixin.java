package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalPassBudget;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import org.spongepowered.asm.mixin.*;import org.spongepowered.asm.mixin.injection.*;
import net.irisshaders.iris.pathways.FullScreenQuadRenderer;
import static org.lwjgl.opengl.GL33.*;
@Pseudo @Mixin(targets="net.irisshaders.iris.pipeline.FinalPassRenderer",remap=false)
public abstract class ThermalFinalSourceMixin {
 @WrapOperation(method="renderFinalPass",at=@At(value="INVOKE",target="Lnet/irisshaders/iris/pathways/FullScreenQuadRenderer;renderQuad()V"),require=0)
 private void slo784$source(FullScreenQuadRenderer renderer,Operation<Void> original){
  if(!ThermalPassBudget.active()||ThermalPassBudget.sceneTexture==0){
   if(dev.sablelightoverhaul.client.ThermalVision.enabled()&&dev.sablelightoverhaul.client.IrisCompat.thermalDirectPack()){
    int p=glGetInteger(GL_CURRENT_PROGRAM),l=glGetUniformLocation(p,"colortex0"),a=glGetInteger(GL_ACTIVE_TEXTURE);
    if(l>=0)try{glActiveTexture(GL_TEXTURE0+glGetUniformi(p,l));dev.sablelightoverhaul.client.ThermalMeanMeter.sample(glGetInteger(GL_TEXTURE_BINDING_2D),true,1,0);}finally{glActiveTexture(a);}
   }
   original.call(renderer);return;
  }
  int program=glGetInteger(GL_CURRENT_PROGRAM),loc=glGetUniformLocation(program,"colortex0");
  if(loc<0){original.call(renderer);return;}
  int unit=glGetUniformi(program,loc),active=glGetInteger(GL_ACTIVE_TEXTURE);glActiveTexture(GL_TEXTURE0+unit);int old=glGetInteger(GL_TEXTURE_BINDING_2D);
  try{dev.sablelightoverhaul.client.ThermalMeanMeter.sample(ThermalPassBudget.sceneTexture,true,1,0);glBindTexture(GL_TEXTURE_2D,ThermalPassBudget.sceneTexture);original.call(renderer);}
  finally{glBindTexture(GL_TEXTURE_2D,old);glActiveTexture(active);}
 }
}
