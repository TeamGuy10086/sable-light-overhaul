package dev.sablelightoverhaul.lighting;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Finds our generators inside Sable sub-levels.
 *
 * <p>Loaded separately, and only reached when Sable is present.
 *
 * <p>The plot's own chunks are walked, exactly the way Sable's own code reaches a plot's block
 * entities, instead of asking the host level for the chunk at a mapped position: a sub-level owns
 * its storage, so the host level is not guaranteed to answer for it. Each block entity is then
 * turned into an anchor, and if the position a chunk reports is not the space anchors use, the same
 * position is mapped through the plot's origin and tried again — so this works whether a plot stores
 * global chunk coordinates or plot-local ones.
 */
public final class SableGenerators {
 private SableGenerators(){}
 /** Whether this world position belongs to a physics body rather than to the world itself. */
 public static boolean owned(ServerLevel level,BlockPos pos){return SourceAnchor.capture(level,pos).ship()!=null;}
 static List<GeneratorServer.Found> scan(ServerLevel level){
  var container=SubLevelContainer.getContainer(level);
  if(container==null)return List.of();
  List<GeneratorServer.Found> found=new ArrayList<>();
  Set<SourceAnchor> seen=new HashSet<>();
  for(var subLevel:container.getAllSubLevels()){
   if(subLevel.isRemoved())continue;
   var plot=subLevel.getPlot();
   for(var holder:plot.getLoadedChunks()){
    var chunk=holder.getChunk();
    if(chunk==null)continue;
    // Include packed NBT, without instantiating unrelated mods' block entities.
    // Promotion mutates the live entity map, so iterate a position snapshot.
    for(var pos:List.copyOf(chunk.getBlockEntitiesPos())){
     if(!(chunk.getBlockState(pos).getBlock() instanceof GeneratorBlock))continue;
     if(!(chunk.getBlockEntity(pos,net.minecraft.world.level.chunk.LevelChunk.EntityCreationType.IMMEDIATE) instanceof GeneratorBlockEntity generator)||generator.isRemoved())continue;
     var anchor=anchorFor(level,plot,chunk,pos);
     if(anchor==null)continue;
     if(!seen.add(anchor))continue;
     found.add(new GeneratorServer.Found(anchor,generator));
    }
   }
  }
  return found;
 }
 /** Restore only our devices after plot attachment. Palette/NBT loads do not call Block.onPlace.
  * Called infrequently, independent of the particle-generator enable switch. No world chunks are loaded.
  */
 static void reconcile(ServerLevel level){
  var container=SubLevelContainer.getContainer(level);
  if(container==null)return;
  var sources=RegisteredSources.get(level);
  Set<SourceAnchor> spots=new HashSet<>(),lights=new HashSet<>();
  for(var entry:sources.entries.values())(entry.spotlight()?spots:lights).add(entry.anchor());
  for(var body:container.getAllSubLevels()){
   if(body.isRemoved())continue;
   var plot=body.getPlot();
   for(var holder:plot.getLoadedChunks()){
    var chunk=holder.getChunk();if(chunk==null)continue;
    for(var pos:List.copyOf(chunk.getBlockEntitiesPos())){
     var state=chunk.getBlockState(pos);var block=state.getBlock();
     if(!(block instanceof SpotlightBlock||block instanceof LightSourceBlock||block instanceof GeneratorBlock||block instanceof DownwashBlock))continue;
     var anchor=anchorFor(level,plot,chunk,pos);
     if(anchor==null||!body.getUniqueId().equals(anchor.ship()))continue;
     var be=chunk.getBlockEntity(pos,net.minecraft.world.level.chunk.LevelChunk.EntityCreationType.IMMEDIATE);
     if(be==null||be.isRemoved())continue;
     if(block instanceof SpotlightBlock&&be instanceof SpotlightBlockEntity){if(spots.add(anchor))sources.spotlight(anchor,true);}
     else if(block instanceof LightSourceBlock&&be instanceof LightSourceBlockEntity&&state.getValue(LightSourceBlock.EMISSION)>0){if(lights.add(anchor))sources.ensure(anchor,2);}
     else if(block instanceof DownwashBlock&&be instanceof DownwashBlockEntity){
      // POWERED was copied, not recomputed. Recheck even when an already-hidden model never updates.
      var actual=anchor.resolve(level);if(actual==null)continue;
      boolean loaded=true;
      for(var side:net.minecraft.core.Direction.values())if(!level.hasChunkAt(actual.relative(side))){loaded=false;break;}
      if(!loaded)continue;
      boolean powered=level.hasNeighborSignal(actual);
      if(powered!=state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED))
       level.setBlock(actual,state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED,powered),net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
     }
    }
   }
  }
 }
 /** The anchor for one block entity, trying both coordinate spaces a plot chunk may report. */
 private static SourceAnchor anchorFor(ServerLevel level,dev.ryanhcode.sable.sublevel.plot.LevelPlot plot,
                                       net.minecraft.world.level.chunk.LevelChunk chunk,BlockPos raw){
  var anchor=SourceAnchor.capture(level,raw);
  if(anchor.ship()!=null)return anchor;
  var global=plot.toGlobal(chunk.getPos());
  BlockPos mapped=new BlockPos((global.x<<4)+(raw.getX()&15),raw.getY(),(global.z<<4)+(raw.getZ()&15));
  anchor=SourceAnchor.capture(level,mapped);
  return anchor.ship()==null?null:anchor;
 }
}
