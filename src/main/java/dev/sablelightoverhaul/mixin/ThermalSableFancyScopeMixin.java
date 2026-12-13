package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.SableHeatScope;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.*;import net.minecraft.client.renderer.*;import org.joml.Matrix4f;
@Pseudo @Mixin(targets="dev.ryanhcode.sable.sublevel.render.dispatcher.FancySubLevelRenderDispatcher",remap=false)
public abstract class ThermalSableFancyScopeMixin {
 @WrapMethod(method="renderSectionLayer")
 private void scope(Iterable<?> levels,RenderType type,ShaderInstance shader,double x,double y,double z,Matrix4f view,Matrix4f projection,float partial,Operation<Void> original){SableHeatScope.enter();try{original.call(levels,type,shader,x,y,z,view,projection,partial);}finally{SableHeatScope.exit();}}
}
