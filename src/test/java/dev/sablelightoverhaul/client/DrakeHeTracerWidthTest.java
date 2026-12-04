package dev.sablelightoverhaul.client;
import dev.sablelightoverhaul.TracerPrism;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DrakeHeTracerWidthTest {
 private static final String HE="wolfsmobs:drake_fin_he_shell";
 @Test void capIsFinalAfterPixelExpansionAtAnyDistance(){
  for(double depth:new double[]{0,30,128,512,2048}){
   double global=ProjectileStreaks.tracerWidth(.29925,.19975,2,500,depth);
   assertEquals(.05,ProjectileStreaks.modelWidth(HE,global));
  }
  assertEquals(.02,ProjectileStreaks.modelWidth(HE,.02));
 }
 @Test void otherExplicitAndUnknownTypesKeepTheirWidth(){
  for(String type:new String[]{null,"createbigcannons:he_shell","createbigcannons:ap_autocannon","wolfsmobs:drake_needle","wolfsmobs:drake_sm6"})
   assertEquals(.19975,ProjectileStreaks.modelWidth(type,.19975));
 }
 @Test void emittedPrismUsesHalfWidthAndHasFiveCentimetreFaceSpan(){
  double width=ProjectileStreaks.modelWidth(HE,ProjectileStreaks.tracerWidth(.29925,.19975,2,500,512));
  double[] bounds={Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY};
  TracerPrism.emit(Vec3.ZERO,new Vec3(0,0,10),width*.5,p->{bounds[0]=Math.min(bounds[0],p.x);bounds[1]=Math.max(bounds[1],p.x);});
  assertEquals(.05,bounds[1]-bounds[0],1e-12);
 }
}
