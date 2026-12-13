package dev.sablelightoverhaul.client;

import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ThermalFireControlCompatibilityTest {
    private static final String SOURCE = "#version 150\nin vec4 v_Color;\nout vec4 fragColor;\nvoid main(){vec4 color=vec4(1);color *= v_Color;fragColor=color;}";
    private static String fireControl(String source) throws Exception {
        Path jar=Files.list(Path.of("D:/DSH/HelloMC/.minecraft/versions"))
            .map(p->p.resolve("mods/create-fire-control-0.9.1.jar")).filter(Files::exists).findFirst().orElseThrow();
        try(var loader=new URLClassLoader(new java.net.URL[]{jar.toUri().toURL()},ClassLoader.getPlatformClassLoader())) {
            return (String)loader.loadClass("com.hooya.stabilizedturret.client.ThermalHighlightShaderPatcher")
                .getMethod("patch",String.class).invoke(null,source);
        }
    }
    private static String compile(String source,String name,boolean expectedSuccess) throws Exception {
        Path dir=Path.of("build/cfc-source-regression");Files.createDirectories(dir);
        Path file=dir.resolve(name+".frag");Files.writeString(file,source);
        Process process=new ProcessBuilder("D:/DSH/McMOD/work/glslang/bin/glslang.exe","-S","frag",file.toString())
            .redirectErrorStream(true).start();
        String log=new String(process.getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
        int code=process.waitFor();Files.writeString(dir.resolve(name+".log"),log);
        assertEquals(expectedSuccess,code==0,log);return log;
    }
    @Test void installed775ReproducesTheMissingFireControlDeclarations() throws Exception {
        try(var loader=new URLClassLoader(new java.net.URL[]{Path.of("libs/baseline-775-r3.jar").toUri().toURL()},ClassLoader.getPlatformClassLoader())) {
            String old=(String)loader.loadClass("dev.sablelightoverhaul.client.ThermalShaderTransform")
                .getMethod("nativeFragment",String.class,String.class).invoke(null,"sodium:blocks/block_layer_opaque.fsh",SOURCE);
            String broken=fireControl(old);
            assertTrue(broken.contains("createFireControlThermalHeat"));
            assertFalse(broken.contains("flat in vec2 createFireControlThermalHeat;"));
            assertTrue(compile(broken,"775-cfc-broken",false).contains("createFireControlThermal"));
        }
    }
    @Test void realFireControlPatcherAndSloCanCompileInEitherOrder() throws Exception {
        String sloFirst=fireControl(ThermalShaderTransform.nativeFragment("sodium:blocks/block_layer_opaque.fsh",SOURCE));
        String cfcFirst=ThermalShaderTransform.nativeFragment("sodium:blocks/block_layer_opaque.fsh",fireControl(SOURCE));
        for(String source:new String[]{sloFirst,cfcFirst}) {
            assertTrue(source.contains("flat in vec2 createFireControlThermalHeat;"));
            assertTrue(source.contains("uniform float createFireControlThermalEnabled;"));
            assertFalse(source.contains("slo_original_main"));
        }
        compile(sloFirst,"776-slo-then-cfc",true);
        compile(cfcFirst,"776-cfc-then-slo",true);
    }
    @Test void conditionalEarlyReturnKeepsItsControlFlowAndReceivesThermalColor() throws Exception {
        String source="#version 150\nout vec4 fragColor;\nvoid main(){fragColor=vec4(1);if(gl_FragCoord.x<1.) return /* keep */ ; if(false)discard;}";
        String result=ThermalShaderTransform.nativeFragment("rendertype_entity_cutout",source);
        assertTrue(result.contains("if(gl_FragCoord.x<1.) {if(sloThermalMode"));
        assertTrue(result.contains("return /* keep */ ;}"));
        assertTrue(result.contains("if(false)discard;"));
        compile(result,"776-conditional-return",true);
    }
}
