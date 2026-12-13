package dev.sablelightoverhaul.client;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ThermalShaderTransformTest {
 private static final String SOURCE="#version 150\nout vec4 fragColor;\nvoid main(){if(false)discard;fragColor=vec4(.3,.2,.1,1);}";
 @Test void normalEntityDrawGetsTemperatureWithoutChangingAlphaOrDiscard(){
  String s=ThermalShaderTransform.nativeFragment("rendertype_entity_cutout",SOURCE);
  assertTrue(s.contains("void main()"));assertFalse(s.contains("slo_original_main"));assertTrue(s.contains("float t=(.2655+.567"));
  assertTrue(s.contains("if(false)discard"));assertTrue(s.contains("fragColor.rgb=vec3(sloTone(t))"));assertFalse(s.contains("fragColor.a="));
 }
 @Test void worldBlocksUseTheirOriginalColorAndOptionalBodyTag(){
  String s=ThermalShaderTransform.nativeFragment("rendertype_solid",SOURCE);assertTrue(s.contains("sloThermalBody>.5?(.2455+.567"));assertTrue(s.contains("dot(fragColor.rgb"));
 }
 @Test void adapterIsIdempotentAndLeavesOurOwnMaskAndUnknownFormatsAlone(){
  String s=ThermalShaderTransform.nativeFragment("rendertype_solid",SOURCE);
  assertEquals(s,ThermalShaderTransform.nativeFragment("rendertype_solid",s));
  assertEquals(SOURCE,ThermalShaderTransform.nativeFragment("sablelightoverhaul:thermal_mask",SOURCE));
  assertEquals("void main(){}",ThermalShaderTransform.nativeFragment("unknown","void main(){}"));
 }
 @Test void flywheelKeepsOitDepthAndAlphaFlow(){
  String s=ThermalShaderTransform.flywheel("void f(){ color = flw_fogFilter(color); color.a*=.5; _flw_accumulate=vec4(color.rgb*color.a,color.a);}");
  assertTrue(s.contains("if(sloThermalMode!=0){float t=.2655+.567"));assertTrue(s.contains("color.a*=.5"));assertTrue(s.contains("_flw_accumulate="));
 }
 @Test void voxyDoesNotConsumeTheFixedBlitUniformSlotsOrInheritHullHeat(){
  String source="#version 460 core\nlayout(location=7)uniform float fogIntensity;\nout vec4 colour;\nvoid main(){colour=vec4(fogIntensity);}";
  String result=ThermalShaderTransform.voxy(source);assertTrue(result.contains("layout(location=31) uniform int sloThermalMode"));assertFalse(result.contains("sloThermalBody"));assertTrue(result.contains("float t=.14+.28*sqrt"));assertEquals(result,ThermalShaderTransform.voxy(result));
 }
 @Test void commentWithOldMainDoesNotStealTheRealEntryPoint(){
  String comment="/*void main() { discarded_version(); }*/\n// void main() { another_old_version(); }\n";
  String source="#version 150\nout vec4 fragColor;\n"+comment+"void main(){fragColor=vec4(1);}";
  String result=ThermalShaderTransform.nativeFragment("rendertype_solid",source);
  assertTrue(result.contains(comment));assertTrue(result.contains("void main(){fragColor=vec4(1);"));assertFalse(result.contains("slo_original_main"));
  assertFalse(result.contains("void slo_original_main"));
 }
 @Test void foreignTextAndUiProgramsRemainByteForByteUnchanged(){
  for(String name:new String[]{"modernui:rendertype_modern_text_sdf_stroke","modernui:rendertype_entity_solid","minecraft:rendertype_text","rendertype_text_see_through","ldlib2:gui_texture","blit_screen"})assertEquals(SOURCE,ThermalShaderTransform.nativeFragment(name,SOURCE),name);
 }
 @Test void explicitVoidParameterAndCommentsBetweenTokensAreHandled(){
  String source="#version 150\nout vec4 fragColor;\nvoid /* preserve this */ main(void){fragColor=vec4(1);}";
  String result=ThermalShaderTransform.nativeFragment("rendertype_solid",source);
  assertTrue(result.contains("void /* preserve this */ main(void)"));
 }
 @Test void ambiguousConditionalEntryPointsAreLeftToTheirOwnCompiler(){
  String source="#version 150\nout vec4 fragColor;\n#if FLAG\nvoid main(){fragColor=vec4(1); }\n#else\nvoid main(){fragColor=vec4(0); }\n#endif";
  assertEquals(source,ThermalShaderTransform.nativeFragment("rendertype_solid",source));
 }
 @Test void quotedPreprocessorTextCannotIntroduceAnEntryOrOutput(){
  String source="#version 150\n#define NOTE \"void main() { out vec4 fake; }\"\nout vec4 fragColor;\nvoid main(){fragColor=vec4(1);}";
  assertTrue(ThermalShaderTransform.nativeFragment("rendertype_solid",source).contains("void main(){fragColor=vec4(1);"));
 }
 @Test void supportedTerrainAndNeoForgeEntityProgramsRemainAdapted(){
  for(String id:new String[]{"minecraft:rendertype_cutout","minecraft:shaders/core/rendertype_solid.fsh","sodium:blocks/block_layer_opaque.fsh","neoforge:rendertype_entity_unlit_translucent"})assertTrue(ThermalShaderTransform.nativeFragment(id,SOURCE).contains("sloThermalMode"),id);
 }
}
