package dev.sablelightoverhaul.client;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
@EventBusSubscriber(modid="sablelightoverhaul",value=Dist.CLIENT)
public final class ThermalPassBudget {
 private ThermalPassBudget(){}
 public static int sceneTexture;private static boolean pack,previous;private static int recovery;
 public static long skippedPasses,keptPasses,skippedShadows,skippedShadowComputes;
 public static final Set<String> SKIP=Set.of("prepare","deferred","deferred1","deferred3","composite","composite2","composite3","composite4","composite5","composite6","composite7","composite8","composite9","composite10","composite11","composite12","composite13","composite14","composite15","composite16");
 public static boolean active(){return pack&&ThermalVision.enabled()&&!Boolean.getBoolean("slo.thermal784.keepPasses");}
 public static int historyReset(){return recovery>0?1:0;}
 public static String normalize(String n){int p=n.lastIndexOf('/');if(p>=0)n=n.substring(p+1);return n.replaceFirst("\\.(fsh|vsh|csh)$","");}
 public static boolean skip(String n){return active()&&SKIP.contains(normalize(n));}
 @SubscribeEvent public static void frame(RenderFrameEvent.Pre e){
  sceneTexture=0;boolean now=ThermalVision.enabled();if(previous&&!now)recovery=4;else if(recovery>0)recovery--;previous=now;
  pack=false;
  if(IrisCompat.shaderPackInUse())try{String n=net.irisshaders.iris.Iris.getIrisConfig().getShaderPackName().orElse("");pack=n.contains("thermal784")||n.contains("thermal785")||n.contains("thermal786");}catch(LinkageError|RuntimeException ignored){}
 }
 public static String diagnostic(){return "kept="+keptPasses+" skipped="+skippedPasses+" shadows="+skippedShadows+" shadowCompute="+skippedShadowComputes+" active="+active();}
}
