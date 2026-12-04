package dev.sablelightoverhaul.mixin;

import java.util.HashSet;
import java.util.Set;
import java.util.function.IntSupplier;
import net.irisshaders.iris.gl.sampler.GlSampler;
import net.irisshaders.iris.gl.state.ValueUpdateNotifier;
import net.irisshaders.iris.gl.texture.TextureType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Each builder is one linked program. Wrappers and all four registration hooks share this guard. */
@Mixin(targets="net.irisshaders.iris.gl.program.ProgramSamplers$Builder",remap=false)
public abstract class IrisSamplerDedupMixin {
    @Unique private final Set<String> slo$boundSamplerNames=new HashSet<>();

    @Unique private static boolean slo$owned(String[] names){
        if(names.length!=1)return false;
        return switch(names[0]){
            case "sloField","sloSpotShadow","sloSmokeAtlas","sloSmokeMask","sloTankSmokeAtlas",
                 "sloDustColumnAtlas","sloPlasmaEndDepth" -> true;
            default -> false;
        };
    }

    @Inject(method="addDynamicSampler(Lnet/irisshaders/iris/gl/texture/TextureType;Ljava/util/function/IntSupplier;Lnet/irisshaders/iris/gl/sampler/GlSampler;ZLnet/irisshaders/iris/gl/state/ValueUpdateNotifier;[Ljava/lang/String;)Z",
        at=@At("HEAD"),cancellable=true)
    private void slo$reuse(TextureType type,IntSupplier texture,GlSampler sampler,boolean defaultSampler,
                           ValueUpdateNotifier notifier,String[] names,CallbackInfoReturnable<Boolean> result){
        if(slo$owned(names)&&slo$boundSamplerNames.contains(names[0]))result.setReturnValue(true);
    }

    @Inject(method="addDynamicSampler(Lnet/irisshaders/iris/gl/texture/TextureType;Ljava/util/function/IntSupplier;Lnet/irisshaders/iris/gl/sampler/GlSampler;ZLnet/irisshaders/iris/gl/state/ValueUpdateNotifier;[Ljava/lang/String;)Z",
        at=@At("RETURN"))
    private void slo$remember(TextureType type,IntSupplier texture,GlSampler sampler,boolean defaultSampler,
                              ValueUpdateNotifier notifier,String[] names,CallbackInfoReturnable<Boolean> result){
        if(Boolean.TRUE.equals(result.getReturnValue())&&slo$owned(names))slo$boundSamplerNames.add(names[0]);
    }
}
