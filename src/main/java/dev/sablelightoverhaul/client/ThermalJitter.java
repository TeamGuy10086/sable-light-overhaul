package dev.sablelightoverhaul.client;

import net.irisshaders.iris.Iris;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import kroppeb.stareval.function.FunctionReturn;
import org.joml.Vector2f;
import org.joml.Vector4f;

/** Read the current Photon custom uniform, not a stale GL program or a guessed frame counter. */
final class ThermalJitter {
    private ThermalJitter() {}
    static void read(Vector4f uv) {
        uv.set(1,1,0,0);
        try {
            var pack=Iris.getCurrentPack().orElse(null);
            if(pack==null)return;
            var options=pack.getShaderPackOptions().getOptionValues();
            if(!options.getBooleanValueOrDefault("TAA"))return;
            var pipeline=Iris.getPipelineManager().getPipeline().orElse(null);
            if(!(pipeline instanceof IrisRenderingPipeline p))return;
            var custom=p.getCustomUniforms();
            if(!custom.hasVariable("taa_offset"))return;
            var value=new FunctionReturn();custom.getVariable("taa_offset").evaluateTo(custom,value);
            if(!(value.objectReturn instanceof Vector2f offset) || !Float.isFinite(offset.x) || !Float.isFinite(offset.y))return;
            boolean upscale=options.getBooleanValueOrDefault("TAAU");
            float scale=upscale?Float.parseFloat(options.getStringValueOrDefault("TAAU_RENDER_SCALE")):1;
            if(!(scale>=.25f&&scale<=1))return;
            float strength=upscale?1:.66f;
            uv.set(scale,scale,offset.x*strength*.5f,offset.y*strength*.5f);
        }catch(RuntimeException|LinkageError unavailable){uv.set(1,1,0,0);}
    }
}
