package dev.sablelightoverhaul;

import dev.sablelightoverhaul.mixin.IrisSamplerDedupMixin;
import java.lang.reflect.Method;
import java.util.function.IntSupplier;
import net.irisshaders.iris.gl.sampler.GlSampler;
import net.irisshaders.iris.gl.state.ValueUpdateNotifier;
import net.irisshaders.iris.gl.texture.TextureType;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IrisSamplerDedupTest {
    private static Method method(String name)throws Exception{
        var method=IrisSamplerDedupMixin.class.getDeclaredMethod(name,TextureType.class,IntSupplier.class,GlSampler.class,
            boolean.class,ValueUpdateNotifier.class,String[].class,CallbackInfoReturnable.class);
        method.setAccessible(true);return method;
    }
    private static boolean add(IrisSamplerDedupMixin guard,String name,boolean active)throws Exception{
        var before=new CallbackInfoReturnable<Boolean>("sampler",true);
        method("slo$reuse").invoke(guard,TextureType.TEXTURE_2D,(IntSupplier)()->0,null,false,null,new String[]{name},before);
        if(before.isCancelled()){assertEquals(true,before.getReturnValue());return false;}
        var after=new CallbackInfoReturnable<Boolean>("sampler",true,active);
        method("slo$remember").invoke(guard,TextureType.TEXTURE_2D,(IntSupplier)()->0,null,false,null,new String[]{name},after);
        return active;
    }
    @Test void repeatedHooksUseOneUnitPerOwnSamplerAndLeaveShadowRoom()throws Exception{
        var guard=new IrisSamplerDedupMixin(){};
        String[] names={"sloField","sloSpotShadow","sloSmokeAtlas","sloSmokeMask","sloTankSmokeAtlas","sloDustColumnAtlas"};
        int units=14;
        for(int pass=0;pass<3;pass++)for(String name:names)if(add(guard,name,true))units++;
        assertEquals(20,units);assertTrue(add(guard,"shadowtex0",true));assertEquals(33,14+3*names.length+1);
    }
    @Test void absentUniformDoesNotBlockALaterSuccessfulRegistration()throws Exception{
        var guard=new IrisSamplerDedupMixin(){};
        assertFalse(add(guard,"sloSmokeAtlas",false));assertTrue(add(guard,"sloSmokeAtlas",true));assertFalse(add(guard,"sloSmokeAtlas",true));
    }
    @Test void programReloadGetsFreshBindingsAndNativeNamesAreNotDeduplicated()throws Exception{
        assertTrue(add(new IrisSamplerDedupMixin(){},"sloField",true));
        var second=new IrisSamplerDedupMixin(){};assertTrue(add(second,"sloField",true));
        assertTrue(add(second,"shadowtex0",true));assertTrue(add(second,"shadowtex0",true));
    }
}
