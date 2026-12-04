package dev.sablelightoverhaul.client;
import dev.sablelightoverhaul.api.ClientExplosionVisualApi;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ClientAirburstVisualsTest {
 @BeforeEach void reset(){ClientAirburstVisuals.clear();}
 record Id(UUID session,long number){}
 @Test void impactAndDetonationOfSameSessionScopedProjectileShareOneClaim(){
  var session=UUID.randomUUID();assertTrue(ClientAirburstVisuals.claim(new Id(session,4),100));
  assertFalse(ClientAirburstVisuals.claim(new Id(session,4),101));
  assertTrue(ClientAirburstVisuals.claim(new Id(UUID.randomUUID(),4),101));
 }
 @Test void budgetRejectedIdsCannotReplayWhenNextTickHasRoom(){
  for(int i=0;i<64;i++)assertTrue(ClientAirburstVisuals.claim(i,1));
  assertFalse(ClientAirburstVisuals.claim(65,1));assertFalse(ClientAirburstVisuals.claim(65,2));
  assertTrue(ClientAirburstVisuals.claim(66,2));
 }
 @Test void recentHistoryIsBoundedAndWorldResetReleasesIt(){
  for(int i=0;i<2049;i++)ClientAirburstVisuals.claim(i,i);
  assertFalse(ClientAirburstVisuals.claim(2048,3000));assertTrue(ClientAirburstVisuals.claim(0,3000));
  ClientAirburstVisuals.clear();assertTrue(ClientAirburstVisuals.claim(2048,3000));
 }
 @Test void badEventsAreRejectedAndUnavailableWorldDoesNotClaimAVisual(){
  assertThrows(IllegalArgumentException.class,()->ClientExplosionVisualApi.airburst(null,"id",Vec3.ZERO,Float.NaN,false,false));
  assertThrows(IllegalArgumentException.class,()->ClientExplosionVisualApi.airburst(null,"id",new Vec3(Double.NaN,0,0),2,false,false));
  assertFalse(ClientExplosionVisualApi.airburst(null,"id",Vec3.ZERO,2,false,false));
 }
}
