package dev.sablelightoverhaul.mixin;
import dev.sablelightoverhaul.client.ThermalToneController;
import org.spongepowered.asm.mixin.*;import org.spongepowered.asm.mixin.injection.*;import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(net.minecraft.client.KeyboardHandler.class)
public abstract class ThermalToneKeysMixin {
 @Inject(method="keyPress",at=@At("HEAD"),cancellable=true)
 private void keys(long window,int key,int scan,int action,int mods,CallbackInfo ci){if(ThermalToneController.key(key,action,mods))ci.cancel();}
}
