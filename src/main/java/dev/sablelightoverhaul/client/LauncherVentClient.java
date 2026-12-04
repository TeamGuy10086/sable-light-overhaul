package dev.sablelightoverhaul.client;
import dev.sablelightoverhaul.*;
import dev.sablelightoverhaul.api.ClientLauncherVentApi.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
/** Own budget and lifecycle; never touches missile-following flame, forward ignition cloud or other effects. */
@EventBusSubscriber(modid=SableLightOverhaul.ID,value=Dist.CLIENT)
public final class LauncherVentClient {
 private static final int MAX_ACTIVE=64,MAX_SMOKE=512,MAX_IDS=1024,PER_TICK=48;
 private static final Map<Object,Entry> entries=new LinkedHashMap<>();
 private static final Map<Object,Long> retired=new LinkedHashMap<>();
 private static final List<LauncherVentSmokeParticle> smoke=new ArrayList<>();
 private static SpriteSet sprites;private static ClientLevel world;private static int epoch,budget;
 private static long budgetTick=Long.MIN_VALUE;
 private LauncherVentClient(){}
 public static void sprites(SpriteSet value){sprites=value;}
 static SpriteSet sprites(){return sprites;}
 static double now(ClientLevel level,float partial){return (ProjectileStreaks.visualTick()+partial)/20.;}
 private static void clear(){for(var e:entries.values()){e.source=null;e.jet.remove();}for(var p:smoke)p.remove();entries.clear();retired.clear();smoke.clear();world=null;budgetTick=Long.MIN_VALUE;}
 @SubscribeEvent public static void logout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event){clear();}
 private static void budget(ClientLevel level){if(budgetTick!=ProjectileStreaks.visualTick()){budgetTick=ProjectileStreaks.visualTick();budget=PER_TICK;smoke.removeIf(p->!p.isAlive());}}
 public static boolean fire(ClientLevel level,Object id,long seed,double duration,Source source){
  var mc=Minecraft.getInstance();if(level==null||level!=mc.level||sprites==null||!MuzzleClientConfig.SPEC.isLoaded())return false;
  if(!ClientFlashes.prepareEffects(level))return true;
  if(world!=level||epoch!=ClientFlashes.visualEpoch()){clear();world=level;epoch=ClientFlashes.visualEpoch();}
  if(entries.containsKey(id)||retired.containsKey(id))return true;
  if(entries.size()>=MAX_ACTIVE){remember(id);return true;}
  while(entries.size()+retired.size()>=MAX_IDS&&!retired.isEmpty())retired.remove(retired.keySet().iterator().next());
  float partial=mc.getTimer().getGameTimeDeltaPartialTick(false);
  var e=new Entry(level,source,seed,duration,now(level,partial));entries.put(id,e);
  e.sample(partial);e.emit(partial);mc.particleEngine.add(e.jet);return true;
 }
 private static void remember(Object id){
  retired.put(id,ProjectileStreaks.visualTick());
  while(entries.size()+retired.size()>MAX_IDS&&!retired.isEmpty())retired.remove(retired.keySet().iterator().next());
 }
 public static void stop(ClientLevel level,Object id){if(world==level){var e=entries.get(id);if(e!=null)e.stop(now(level,Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)));}}
 @SubscribeEvent public static void tick(ClientTickEvent.Post event){
  var mc=Minecraft.getInstance();var level=mc.level;
  if(level==null||world!=level||epoch!=ClientFlashes.visualEpoch()||!ClientFlashes.effectsEnabled()){clear();return;}
  if(mc.isPaused())return;budget(level);
  var ordered=new ArrayList<>(entries.entrySet());
  int offset=ordered.isEmpty()?0:Math.floorMod(level.getGameTime(),ordered.size());
  for(int i=0;i<ordered.size();i++){
   var row=ordered.get((i+offset)%ordered.size());var e=row.getValue();
   if(e.state.finished(now(level,0))){e.jet.remove();e.source=null;entries.remove(row.getKey());remember(row.getKey());continue;}
   e.sample(0);
   // The visible jet emits using its render pose; offscreen sources retain a bounded tick fallback.
   if(e.renderedTick<ProjectileStreaks.visualTick()-1)e.emit(0);
  }
 }
 static final class Entry {
  final ClientLevel level;final int bornEpoch=ClientFlashes.visualEpoch();final long seed;final LauncherVentModel.State state;
  final LauncherVentJetParticle jet;Source source;Frame frame;double power;long renderedTick=Long.MIN_VALUE,serial;
  Entry(ClientLevel level,Source source,long seed,double duration,double time){this.level=level;this.source=source;this.seed=seed;state=new LauncherVentModel.State(time,duration);jet=new LauncherVentJetParticle(level,this);}
  boolean valid(){return level==Minecraft.getInstance().level&&bornEpoch==ClientFlashes.visualEpoch()&&ClientFlashes.effectsEnabled();}
  void stop(double time){state.stop(time);source=null;}
  Frame sample(float partial){
   if(!valid())return null;double time=now(level,partial);
   if(!state.emitting(time)){source=null;return frame;}
   if(source!=null){var current=source.sample(level,partial);if(current==null){stop(time);return frame;}frame=current;if(current.emitting())power=current.power();jet.locate(frame);if(!current.emitting())stop(time);}
   return frame;
  }
  void emit(float partial){
   if(frame==null||!valid()||power<=0||!frame.emitting()||!state.claimEmission(now(level,partial),ProjectileStreaks.visualTick()))return;
   var mc=Minecraft.getInstance();if(mc.player==null||frame.origin().distanceToSqr(mc.player.position())>256*256)return;
   budget(level);int count=Math.min(LauncherVentModel.smokePerTick(power),Math.min(budget,MAX_SMOKE-smoke.size()));budget-=count;
   if(count<=0)return;
   var rng=RandomSource.create(seed+serial++*9973);
   for(int i=0;i<count;i++){var puff=new LauncherVentSmokeParticle(level,frame,rng,sprites);smoke.add(puff);mc.particleEngine.add(puff);}
  }
 }
}
