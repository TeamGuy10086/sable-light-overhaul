package dev.sablelightoverhaul.client;
import static org.lwjgl.opengl.GL20.*;
public final class ThermalToneUniforms {
 private ThermalToneUniforms(){}
 public static void bind(int p){
  if(!ThermalVision.enabled()||p<=0)return;
  boolean nativePath=!IrisCompat.shaderPackInUse();
  int a=glGetUniformLocation(p,"sloThermalGain"),b=glGetUniformLocation(p,"sloThermalBias");
  if(a>=0)ThermalUniforms.scalar(p,a,nativePath?ThermalToneController.gain():1);
  if(b>=0)ThermalUniforms.scalar(p,b,nativePath?ThermalToneController.bias():0);
 }
}
