package dev.sablelightoverhaul.mixin;
import java.util.*;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.*;
import org.spongepowered.asm.service.MixinService;
/** Optional adapters are limited to verified host layouts; none resolve host classes during discovery. */
public final class ThermalWorldMixinPlugin implements IMixinConfigPlugin {
 private static boolean version(String id,String prefix){
  var list=net.neoforged.fml.loading.LoadingModList.get();
  return list!=null&&list.getMods().stream().anyMatch(m->m.getModId().equals(id)&&m.getVersion().toString().startsWith(prefix));
 }
 public boolean shouldApplyMixin(String target,String mixin){
  if(mixin.contains("ThermalSodium")&&!version("sodium","0.8.12"))return false;
  if(mixin.endsWith("ThermalIrisBlockMetadataMixin")&&(!version("iris","1.8.14")||!version("sodium","0.8.12")))return false;
  try{MixinService.getService().getBytecodeProvider().getClassNode(target);return true;}
  catch(ClassNotFoundException|java.io.IOException missing){return false;}
 }
 public void onLoad(String p){}public String getRefMapperConfig(){return null;}public List<String> getMixins(){return null;}
 public void acceptTargets(Set<String> a,Set<String>b){}public void preApply(String t,ClassNode n,String m,IMixinInfo i){}public void postApply(String t,ClassNode n,String m,IMixinInfo i){}
}
