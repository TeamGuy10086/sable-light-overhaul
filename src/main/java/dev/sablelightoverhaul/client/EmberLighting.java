package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.lighting.SourceColor;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/** Sparse RGB probes, evaluated on the render thread once per burst/active wake, not per puff. */
final class EmberLighting {
    private static final float[] tint = new float[3];
    static void sample(Vec3 point, float[] out, int offset) {
        var level = Minecraft.getInstance().level;
        var pos = BlockPos.containing(point);
        double ambient = level.getSkyDarken(1f);
        if (level.hasChunkAt(pos)) {
            double sky = level.getBrightness(LightLayer.SKY, pos) / 15.;
            double block = level.getBrightness(LightLayer.BLOCK, pos) / 15.;
            ambient = Math.max(sky * ambient, block);
        }
        float base = .07f + .93f*(float)ambient;
        float r=0, g=0, b=0;
        for (var light : GpuLightRenderer.smokeLights()) {
            float weight=(float)(light.at(point.x,point.y,point.z)*light.radiance/15.);
            if (!(weight>0)) continue;
            SourceColor.rgb(light.color,(int)level.getGameTime(),tint,
                    ExtraConfig.GPU_RED.get().floatValue(), ExtraConfig.GPU_GREEN.get().floatValue(),
                    ExtraConfig.GPU_BLUE.get().floatValue());
            // Use the strongest contribution in each channel (coincident flash emitters).
            r=Math.max(r,tint[0]*weight);
            g=Math.max(g,tint[1]*weight);
            b=Math.max(b,tint[2]*weight);
        }
        out[offset]=base+Math.min(2f,r);
        out[offset+1]=base+Math.min(2f,g);
        out[offset+2]=base+Math.min(2f,b);
    }

    // Centre, top, -X, +X, -Z, +Z. GLSL interpolates these in volume coordinates.
    static void volume(Vec3 center,float radius,float[] out,int row) {
        int at=18*row;
        sample(center.add(0,.35,0),out,at);
        sample(center.add(0,1.5*radius,0),out,at+3);
        double y=.42*radius;
        sample(center.add(-radius,y,0),out,at+6);
        sample(center.add(radius,y,0),out,at+9);
        sample(center.add(0,y,-radius),out,at+12);
        sample(center.add(0,y,radius),out,at+15);
    }
}
