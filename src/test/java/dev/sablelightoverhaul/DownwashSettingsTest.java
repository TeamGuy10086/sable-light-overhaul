package dev.sablelightoverhaul;
import dev.sablelightoverhaul.lighting.*;
import io.netty.buffer.Unpooled;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DownwashSettingsTest {
 @Test void requestedDefaultsAndMonotonicDistanceEnvelope(){
  var s=DownwashSettings.DEFAULT;
  assertEquals(1,s.maxStrength());assertEquals(1,s.nearDistance());assertEquals(0,s.minStrength());assertEquals(30,s.farDistance());
  assertEquals(1,s.strength(0));assertEquals(1,s.strength(1));assertEquals(0,s.strength(30));assertEquals(0,s.strength(100));
  double last=1;for(int i=1;i<60;i++){double n=s.strength(i*.5);assertTrue(n<=last&&n>=0);last=n;}
 }
 @Test void allControlsSurviveNbtAndOldBlocksReceiveDefaults(){
  var s=new DownwashSettings(12,2,3,2,4,.2,45,false,false,false,true);
  assertEquals(s,DownwashSettings.load(s.save()));assertEquals(DownwashSettings.DEFAULT,DownwashSettings.load(new CompoundTag()));
  var bad=s.save();bad.putDouble("Width",Double.NaN);assertEquals(DownwashSettings.DEFAULT,DownwashSettings.load(bad));
 }
 @Test void networkPreservesShipAnchorAndEveryValue(){
  var s=new DownwashSettings(10,2,3,3,2,.1,64,true,false,false,true);
  var p=new DownwashSettingsPayload(new SourceAnchor(UUID.randomUUID(),new BlockPos(-22,7,12)),s,40);
  var b=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
  try{DownwashSettingsPayload.CODEC.encode(b,p);assertEquals(p,DownwashSettingsPayload.CODEC.decode(b));assertFalse(b.isReadable());}finally{b.release();}
 }
 @Test void invalidNumbersAndInvertedEndpointsAreRejectedBeforeServerWrites(){
  assertThrows(IllegalArgumentException.class,()->new DownwashSettings(6,1,1,1,30,0,1,true,true,true,false));
  assertThrows(IllegalArgumentException.class,()->new DownwashSettings(6,1,1,1,1,2,30,true,true,true,false));
  assertThrows(IllegalArgumentException.class,()->new DownwashSettings(6,1,Double.POSITIVE_INFINITY,1,1,0,30,true,true,true,false));
 }
}
