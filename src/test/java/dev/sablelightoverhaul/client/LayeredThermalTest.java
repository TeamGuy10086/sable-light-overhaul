package dev.sablelightoverhaul.client;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class LayeredThermalTest {
 static final String S="#version 150\nout vec4 fragColor;\nvoid main(){if(false)discard;fragColor=vec4(.3,.2,.1,.6);}";
 @Test void retainsGeometryAlphaAndCutout(){var s=ThermalShaderTransform.nativeFragment("rendertype_entity_cutout",S);assertTrue(s.contains("if(false)discard"));assertTrue(s.contains("vec4(.3,.2,.1,.6)"));assertTrue(s.contains(".2655+.567*sqrt"));assertFalse(s.contains("fragColor.a="));}
 @Test void unknownAndGuiStayUntouched(){for(String n:new String[]{"modernui:rendertype_text","rendertype_text","wolfmisc:glyph_v1"})assertEquals(S,ThermalShaderTransform.nativeFragment(n,S));}
 @Test void instancingKeepsOriginalAlphaAndAccumulator(){var s=ThermalShaderTransform.flywheel("void f(){color = flw_fogFilter(color);color.a*=.5;_flw_accumulate=vec4(color.rgb*color.a,color.a);}");assertTrue(s.contains(".2655+.567*sqrt"));assertTrue(s.contains("color.a*=.5"));assertTrue(s.contains("_flw_accumulate="));}
 @Test void voxelFixedLocationsRetained(){var s=ThermalShaderTransform.voxy("#version 460 core\nlayout(location=0)out vec4 fragColor;\nvoid main(){fragColor=vec4(1);}");assertTrue(s.contains("layout(location=31) uniform int sloThermalMode"));assertFalse(s.contains("sloThermalBody"));}
}
