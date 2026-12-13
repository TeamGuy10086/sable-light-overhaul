package dev.sablelightoverhaul.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import static org.lwjgl.glfw.GLFW.*;

@EventBusSubscriber(modid="sablelightoverhaul",value=Dist.CLIENT)
public final class ThermalToneController {
 public static final ThermalToneModel MODEL=new ThermalToneModel();
 private static Object world;private static long last;private static float gain=1,bias;private static double mean=.25;
 private static boolean wasEnabled;
 private ThermalToneController(){}
 public static boolean holdingTool(){var p=Minecraft.getInstance().player;return p!=null&&(p.getMainHandItem().is(dev.sablelightoverhaul.lighting.LightingBlocks.THERMAL_TEST.get())||p.getOffhandItem().is(dev.sablelightoverhaul.lighting.LightingBlocks.THERMAL_TEST.get()));}
 public static float gain(){return gain;}public static float bias(){return bias;}public static double mean(){return mean;}
 public static boolean key(int key,int action,int mods){
  var m=Minecraft.getInstance();if(!ThermalVision.enabled()||!holdingTool()||m.screen!=null||(mods&GLFW_MOD_CONTROL)==0||key<GLFW_KEY_1||key>GLFW_KEY_4)return false;
  if(action==GLFW_PRESS){switch(key){case GLFW_KEY_1->MODEL.select(ThermalToneModel.Channel.CONTRAST);case GLFW_KEY_2->MODEL.select(ThermalToneModel.Channel.OFFSET);case GLFW_KEY_3->MODEL.toggleOffset();case GLFW_KEY_4->MODEL.toggleGain();}message();}
  return true;
 }
 @SubscribeEvent public static void scroll(InputEvent.MouseScrollingEvent e){
  var m=Minecraft.getInstance();if(!ThermalVision.enabled()||!holdingTool()||m.screen!=null||MODEL.channel==ThermalToneModel.Channel.NONE||e.getScrollDeltaY()==0)return;
  MODEL.scroll(e.getScrollDeltaY());e.setCanceled(true);message();
 }
 public static void message() {
  var player = Minecraft.getInstance().player;
  if (player == null) return;
  String channel = switch (MODEL.channel) {
   case CONTRAST -> "contrast";
   case OFFSET -> "offset";
   default -> "scroll_default";
  };
  player.displayClientMessage(Component.translatable("sablelightoverhaul.thermal.tone",
    Component.translatable("sablelightoverhaul.thermal." + channel),
    String.format(java.util.Locale.ROOT, "%.2f", MODEL.contrast),
    String.format(java.util.Locale.ROOT, "%+.2f", MODEL.offset),
    Component.translatable("sablelightoverhaul.thermal.state." + (MODEL.autoOffset ? "on" : "off")),
    Component.translatable("sablelightoverhaul.thermal.state." + (MODEL.autoGain ? "on" : "off"))), true);
 }
 public static void acceptMean(double measured,boolean raw,float usedGain,float usedBias){
  if(!Double.isFinite(measured))return;
  // Native draws already contain the affine map. Invert the scalar mean, with bounded
  // fallback when clipping lost information. Photon supplies the unmodified scene.
  mean=ThermalToneModel.clamp(raw?measured:(measured-usedBias)/Math.max(.25f,usedGain),0,1);
 }
 @SubscribeEvent public static void frame(RenderFrameEvent.Pre e){
  var m=Minecraft.getInstance();boolean on=ThermalVision.enabled();if(!holdingTool())MODEL.channel=ThermalToneModel.Channel.NONE;
  if(world!=m.level){world=m.level;mean=.25;ThermalMeanMeter.release();MODEL.channel=ThermalToneModel.Channel.NONE;last=0;}
  if(!on){if(wasEnabled)ThermalMeanMeter.release();wasEnabled=false;last=0;return;}wasEnabled=true;
  ThermalMeanMeter.poll();long now=System.nanoTime();double dt=last==0?1:Math.min(.1,(now-last)/1e9);last=now;
  var target=MODEL.coefficients(mean);float a=MODEL.needsMean()?(float)(1-Math.exp(-dt/.3)):1;
  gain+=(target.gain()-gain)*a;bias+=(target.bias()-bias)*a;
 }
 @SubscribeEvent public static void world(RenderLevelStageEvent e){
  if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_LEVEL&&ThermalVision.enabled()&&!IrisCompat.shaderPackInUse()){
   var t=Minecraft.getInstance().getMainRenderTarget();ThermalMeanMeter.sample(t.getColorTextureId(),false,gain,bias);
  }
 }
}
