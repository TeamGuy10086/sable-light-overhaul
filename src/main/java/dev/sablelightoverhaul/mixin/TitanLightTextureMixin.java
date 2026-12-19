package dev.sablelightoverhaul.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.sablelightoverhaul.client.TitanPreview;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LightTexture.class)
abstract class TitanLightTextureMixin {
    @ModifyExpressionValue(method="updateLightTexture", at=@At(value="INVOKE",
        target="Lnet/minecraft/client/multiplayer/ClientLevel;getSkyDarken(F)F"), require=0)
    private float slo$titanDaylight(float base){
        return TitanPreview.skyBrightness(base);
    }
}
