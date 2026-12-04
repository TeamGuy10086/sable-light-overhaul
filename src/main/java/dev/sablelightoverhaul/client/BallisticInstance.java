package dev.sablelightoverhaul.client;

import dev.engine_room.flywheel.api.instance.InstanceHandle;
import dev.engine_room.flywheel.api.instance.InstanceType;
import dev.engine_room.flywheel.api.layout.FloatRepr;
import dev.engine_room.flywheel.api.layout.LayoutBuilder;
import dev.engine_room.flywheel.lib.instance.AbstractInstance;
import dev.engine_room.flywheel.lib.instance.SimpleInstanceType;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.system.MemoryUtil;

/** Immutable birth parameters. GPU evaluates motion; only a render-origin rebase rewrites them. */
final class BallisticInstance extends AbstractInstance {
    static final InstanceType<BallisticInstance> TYPE=SimpleInstanceType.builder(BallisticInstance::new)
        .layout(LayoutBuilder.create().vector("originLife",FloatRepr.FLOAT,4)
            .vector("motion",FloatRepr.FLOAT,4).vector("timing",FloatRepr.FLOAT,4)
            .vector("style",FloatRepr.FLOAT,4).vector("color",FloatRepr.FLOAT,4).build())
        .writer((ptr,i)->{for(int j=0;j<i.data.length;j++)MemoryUtil.memPutFloat(ptr+j*4L,i.data[j]);})
        .vertexShader(ResourceLocation.fromNamespaceAndPath("sablelightoverhaul","instance/ballistic.vert"))
        .cullShader(ResourceLocation.fromNamespaceAndPath("sablelightoverhaul","instance/ballistic_cull.glsl")).build();
    final float[] data=new float[20];
    BallisticInstance(InstanceType<?> type,InstanceHandle handle){super(type,handle);}
}
