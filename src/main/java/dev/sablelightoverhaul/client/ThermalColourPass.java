package dev.sablelightoverhaul.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
/** Opt-in world colour draws after the pack's final. No new target, shader, sampler or fullscreen draw. */
public final class ThermalColourPass {
 private static final FrameDrawQueue<ClientLevel> QUEUE=new FrameDrawQueue<>();
 private static final java.util.Set<Class<?>> REPORTED=new java.util.HashSet<>();
 private ThermalColourPass(){}
 public static void beginFrame(){QUEUE.begin(Minecraft.getInstance().level);}
 public static void beginWorld(){QUEUE.enterWorld();}
 public static void endWorld(){QUEUE.leaveWorld();}
 public static void abortWorld(){QUEUE.clear();}
 public static boolean offer(ClientLevel level,Object key,Runnable draw){
  return ThermalVision.enabled()&&QUEUE.offer(level,key,draw);
 }
 public static void finishWorld(){
  var draws=QUEUE.drain(Minecraft.getInstance().level);
  if(draws.isEmpty())return;
  // Callers keep their own matrices/depth policy. Outer state boundary protects the following GUI.
  try(NativeRenderState state=NativeRenderState.capture()){
   for(var draw:draws){
    try{draw.run();}
    catch(VirtualMachineError|ThreadDeath fatal){throw fatal;}
    catch(Throwable failure){
     if(REPORTED.size()<128&&REPORTED.add(draw.getClass()))
      com.mojang.logging.LogUtils.getLogger().error("SLO thermal colour callback failed (reported once per callback class)",failure);
    }
   }
  }
 }
}
