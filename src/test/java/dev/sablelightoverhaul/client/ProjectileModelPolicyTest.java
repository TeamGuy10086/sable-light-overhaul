package dev.sablelightoverhaul.client;
import dev.sablelightoverhaul.api.ClientProjectileModelsApi;
import dev.sablelightoverhaul.api.ClientProjectileModelsApi.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ProjectileModelPolicyTest {
 @Test void ordinaryBodiesAreOffWhileTheTwoRequestedDrakeBodiesRemainOn(){
  for(String type:new String[]{"createbigcannons:he_shell","createbigcannons:ap_shell","createbigcannons:ap_autocannon","createbigcannons:flak_autocannon","createbigcannons:machine_gun_bullet","sablehostile:shell_203mm_he"})assertFalse(ClientProjectileModelsApi.enabled(type),type);
  assertTrue(ClientProjectileModelsApi.enabled("wolfsmobs:drake_fin_he_shell"));
  assertTrue(ClientProjectileModelsApi.enabled("wolfsmobs:drake_needle"));
 }
 @Test void missileAndRocketDefaultsDoNotDependOnNativeOrMathematicalCarriers(){
  for(String type:new String[]{"chimera:missile","future:guided_missile","future:rocket","future:unguided_rocket_round","wolfsmobs:drake_sm6","wolfsmobs:drake_air_essm","wolfsmobs:abyss_lrasm"}){
   assertTrue(ClientProjectileModelsApi.enabled(type),type);
   assertFalse(ClientProjectileModelsApi.useLod(type,899.99));
   assertTrue(ClientProjectileModelsApi.useLod(type,900));
   assertTrue(ClientProjectileModelsApi.useLod(type,10000));
  }
 }
 @Test void explicitCategoryAndRequestsSupportFutureNamesAndLodOverrides(){
  ClientProjectileModelsApi.declare("model_policy_test:dart",Kind.ROCKET);
  assertTrue(ClientProjectileModelsApi.enabled("model_policy_test:dart"));
  ClientProjectileModelsApi.declare("model_policy_test:shell",Kind.SHELL);
  assertFalse(ClientProjectileModelsApi.enabled("model_policy_test:shell"));
  ClientProjectileModelsApi.request("model_policy_test:shell",Kind.SHELL);
  assertTrue(ClientProjectileModelsApi.enabled("model_policy_test:shell"));
  ClientProjectileModelsApi.register("model_policy_test:dart",new Profile(Kind.ROCKET,true,60));
  assertFalse(ClientProjectileModelsApi.useLod("model_policy_test:dart",3599));
  assertTrue(ClientProjectileModelsApi.useLod("model_policy_test:dart",3600));
  assertThrows(IllegalArgumentException.class,()->new Profile(Kind.MISSILE,true,Double.NaN));
 }
}
