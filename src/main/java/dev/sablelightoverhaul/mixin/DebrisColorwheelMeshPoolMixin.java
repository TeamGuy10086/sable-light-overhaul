package dev.sablelightoverhaul.mixin;

import dev.sablelightoverhaul.client.DebrisMeshResidency;
import dev.engine_room.flywheel.api.model.Mesh;
import dev.engine_room.flywheel.backend.util.ReferenceCounted;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="dev.djefrey.colorwheel.engine.ClrwlMeshPool",remap=false)
abstract class DebrisColorwheelMeshPoolMixin {
    @Inject(method="alloc",at=@At("RETURN"),require=0)
    private void keep(Mesh mesh,CallbackInfoReturnable<?> result) {
        if(result.getReturnValue() instanceof ReferenceCounted ref)
            DebrisMeshResidency.retain(this,mesh,ref::acquire,ref::release,ref::isDeleted);
    }
    @Inject(method="delete",at=@At("HEAD"),require=0)
    private void dispose(CallbackInfo ci){DebrisMeshResidency.releasePool(this);}
}
