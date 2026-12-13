package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalOwnedSmoke;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.*;
@Mixin(targets="dev.sablelightoverhaul.client.ImpactExplosionSmoke",remap=false)
abstract class ThermalImpactSmokeStateMixin extends Particle implements ThermalOwnedSmoke {
 @Shadow private int luminousTicks;
 protected ThermalImpactSmokeStateMixin(ClientLevel level,double x,double y,double z){super(level,x,y,z);}
 public boolean slo$thermalHot(float partial){return age+partial<luminousTicks;}
}
