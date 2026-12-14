package dev.sablelightoverhaul.mixin;
import com.google.common.collect.ImmutableList;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.sablelightoverhaul.client.ThermalPassBudget;
import org.spongepowered.asm.mixin.*;
import java.lang.reflect.Field;
import dev.sablelightoverhaul.client.Embercloud;
import net.irisshaders.iris.gl.framebuffer.GlFramebuffer;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import static org.lwjgl.opengl.GL32C.*;
@Pseudo
@Mixin(targets="net.irisshaders.iris.pipeline.CompositeRenderer",remap=false)
public abstract class ThermalPassFilterMixin {
 @Shadow @Final @Mutable private ImmutableList<Object> passes;
 @Unique private ImmutableList<Object> slo784$source,slo784$filtered;
 @Unique private boolean slo784$failed;
 @Unique private Object slo784$scenePass;
 @Unique private Field slo784$framebuffer;
 @WrapMethod(method="renderAll")
 private void slo784$minimal(Operation<Void> original){
  if(!ThermalPassBudget.active()||slo784$failed){original.call();return;}
  var old=passes;
  try{
   if(slo784$source!=old){
    var next=ImmutableList.<Object>builder();var names=new java.util.ArrayList<String>();
    for(Object p:old){Class<?> c=p.getClass();Field f=null;while(c!=null&&f==null){try{f=c.getDeclaredField("name");}catch(NoSuchFieldException x){c=c.getSuperclass();}}
     if(f==null)throw new IllegalStateException("Unknown Iris pass metadata");f.setAccessible(true);String name=String.valueOf(f.get(p));
     if(ThermalPassBudget.normalize(name).equals("composite1"))slo784$scenePass=p;
     if(!ThermalPassBudget.skip(name))next.add(p);else names.add(name);
    }
    slo784$source=old;slo784$filtered=next.build();com.mojang.logging.LogUtils.getLogger().info("THERMAL784 filtered Iris passes {}",names);
   }
  }catch(ReflectiveOperationException|RuntimeException error){slo784$failed=true;com.mojang.logging.LogUtils.getLogger().warn("Thermal784 pass filter unavailable; keep original routing",error);original.call();return;}
  passes=slo784$filtered;ThermalPassBudget.keptPasses+=passes.size();ThermalPassBudget.skippedPasses+=old.size()-passes.size();
  try{original.call();
   if(slo784$scenePass!=null){
    if(slo784$framebuffer==null){slo784$framebuffer=slo784$scenePass.getClass().getDeclaredField("framebuffer");slo784$framebuffer.setAccessible(true);}
    var fb=(net.irisshaders.iris.gl.framebuffer.GlFramebuffer)slo784$framebuffer.get(slo784$scenePass);
    int read=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER_BINDING);
    try{org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER,fb.getId());
     ThermalPassBudget.sceneTexture=org.lwjgl.opengl.GL30.glGetFramebufferAttachmentParameteri(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER,org.lwjgl.opengl.GL30.GL_COLOR_ATTACHMENT0,org.lwjgl.opengl.GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
    }finally{org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER,read);}
   }
  }catch(ReflectiveOperationException error){slo784$failed=true;com.mojang.logging.LogUtils.getLogger().error("Thermal784 scene routing failed; preserve full pipeline next frame",error);}
  finally{passes=old;}
 }

    // Optional Photon volume submission at the same scene boundary, before TAA.
    @Unique private ImmutableList<Object> slo$seen;
    @Unique private int slo$colorPass=-1;

    @Inject(method="renderAll",at=@At(value="INVOKE",
        target="Lnet/irisshaders/iris/pathways/FullScreenQuadRenderer;renderQuad()V",shift=At.Shift.AFTER),require=0)
    private void slo$afterQuad(CallbackInfo ci) {
        if (!Embercloud.wantsPhoton()) return;
        if (slo$seen!=passes) {
            slo$seen=passes;
            slo$colorPass=-1;
            try {
                for (Object pass:passes) {
                    Class<?> type=pass.getClass();
                    while(type!=null) {
                        try {
                            var field=type.getDeclaredField("name");
                            field.setAccessible(true);
                            if ("composite1".equals(dev.sablelightoverhaul.client.ThermalPassBudget.normalize(String.valueOf(field.get(pass))))) {
                                var f=type.getDeclaredField("framebuffer");
                                f.setAccessible(true);
                                if (f.get(pass) instanceof GlFramebuffer fb) slo$colorPass=fb.getId();
                            }
                            break;
                        } catch (NoSuchFieldException absent) { type=type.getSuperclass(); }
                    }
                }
            } catch (ReflectiveOperationException|RuntimeException|LinkageError ex) {
                com.mojang.logging.LogUtils.getLogger().warn("Embercloud using late composition",ex);
            }
        }
        if (slo$colorPass<=0 || glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING)!=slo$colorPass) return;
        if (glGetFramebufferAttachmentParameteri(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,
                GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE)!=GL_TEXTURE) return;
        Embercloud.afterScene(glGetFramebufferAttachmentParameteri(GL_DRAW_FRAMEBUFFER,
                GL_COLOR_ATTACHMENT0,GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME));
    }
}
