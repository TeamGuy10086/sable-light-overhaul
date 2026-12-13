package dev.sablelightoverhaul.client;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.security.MessageDigest;
import net.neoforged.fml.ModList;

/** No references to MW classes. Audited class fingerprints are capabilities, not guessed name heuristics. */
public final class MianbaoThermalSmoke {
 private static final java.util.Map<String,String> CATALOG=load();
 private static final Set<String> cold=ConcurrentHashMap.newKeySet(),warned=ConcurrentHashMap.newKeySet();
 private static volatile boolean ready;
 private MianbaoThermalSmoke(){}
 private static Map<String,String> load(){
  try(var in=MianbaoThermalSmoke.class.getResourceAsStream("/assets/sablelightoverhaul/compat/mianbao-smoke-781.json")){
   if(in==null)return Map.of();
   var object=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
   var map=new HashMap<String,String>();object.entrySet().forEach(e->map.put(e.getKey(),e.getValue().getAsString()));return Map.copyOf(map);
  }catch(java.io.IOException|RuntimeException ex){com.mojang.logging.LogUtils.getLogger().warn("SLO thermal MW catalog unavailable; preserve original particles",ex);return Map.of();}
 }
 public static boolean fingerprintMatches(String expected,byte[] bytes){
  if(expected==null||bytes==null)return false;
  try{return expected.equalsIgnoreCase(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));}
  catch(java.security.NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
 }
 public static void prepare(){
  if(!ModList.get().isLoaded("mianbaos_modernwarfare")){ready=true;return;}
  java.util.concurrent.CompletableFuture.runAsync(()->{
   int mismatch=0;
   for(var e:CATALOG.entrySet()){
    try(var in=MianbaoThermalSmoke.class.getClassLoader().getResourceAsStream(e.getKey().replace('.','/')+".class")){
     if(in!=null&&fingerprintMatches(e.getValue(),in.readAllBytes()))cold.add(e.getKey());else mismatch++;
    }catch(java.io.IOException|RuntimeException|LinkageError ex){mismatch++;}
   }
   ready=true;
   com.mojang.logging.LogUtils.getLogger().info("SLO thermal MW smoke: verified={} mismatch={} (unverified classes keep original draw)",cold.size(),mismatch);
  });
 }
 public static boolean hidden(Class<?> type){
  String name=type.getName();if(!CATALOG.containsKey(name))return false;
  if(cold.contains(name))return true;
  if(ready&&warned.add(name))com.mojang.logging.LogUtils.getLogger().warn("SLO thermal MW smoke fallback for {}: missing/changed class fingerprint; preserving original rendering",name);
  return false;
 }
 public static int verifiedCount(){return cold.size();}
}
