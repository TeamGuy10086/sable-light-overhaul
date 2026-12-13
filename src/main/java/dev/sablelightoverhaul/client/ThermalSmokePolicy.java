package dev.sablelightoverhaul.client;
import net.minecraft.client.particle.Particle;
import java.util.Set;
/** Render-only rejection. Never removes from simulation queues or changes particle age/physics. */
public final class ThermalSmokePolicy {
 private ThermalSmokePolicy(){}
 private static final Set<String> COLD=Set.of(
  "dev.sablelightoverhaul.client.SmokeParticle","dev.sablelightoverhaul.client.TankAfterSmokeParticle",
  "dev.sablelightoverhaul.client.WeaponMuzzleSmoke","dev.sablelightoverhaul.client.DownwashParticle",
  "dev.sablelightoverhaul.client.GroundDustParticle","dev.sablelightoverhaul.client.GroundDustFieldParticle",
  "dev.sablelightoverhaul.client.HullDustParticle","dev.sablelightoverhaul.client.ExplosionTrailMesh$Segment");
 public static boolean hidden(Particle particle,float partial){
  if(!ThermalVision.enabled())return false;
  if(particle instanceof TrackedSmoke smoke)return smoke.slo$heat()<=0;
  if(particle instanceof ThermalOwnedSmoke smoke)return !smoke.slo$thermalHot(partial);
  if(COLD.contains(particle.getClass().getName()))return true;
  return MianbaoThermalSmoke.hidden(particle.getClass());
 }
}
