package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import net.minecraft.client.renderer.ShaderInstance;
import static org.lwjgl.opengl.GL33.*;

/** State boundary for native light/refraction passes; no allocation or queries on inactive passes. */
final class NativeRenderState implements AutoCloseable {
    private final int draw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING), read = glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
    private final int program = glGetInteger(GL_CURRENT_PROGRAM), vao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
    private final int array = glGetInteger(GL_ARRAY_BUFFER_BINDING), active = glGetInteger(GL_ACTIVE_TEXTURE);
    private final int depthFunc = glGetInteger(GL_DEPTH_FUNC);
    private final int srcRgb = glGetInteger(GL_BLEND_SRC_RGB), dstRgb = glGetInteger(GL_BLEND_DST_RGB);
    private final int srcAlpha = glGetInteger(GL_BLEND_SRC_ALPHA), dstAlpha = glGetInteger(GL_BLEND_DST_ALPHA);
    private final int eqRgb = glGetInteger(GL_BLEND_EQUATION_RGB), eqAlpha = glGetInteger(GL_BLEND_EQUATION_ALPHA);
    private final boolean cull = glIsEnabled(GL_CULL_FACE), blend = glIsEnabled(GL_BLEND);
    private final boolean depth = glIsEnabled(GL_DEPTH_TEST), depthMask = glGetBoolean(GL_DEPTH_WRITEMASK);
    private final boolean scissor = glIsEnabled(GL_SCISSOR_TEST);
    private final int pack = glGetInteger(GL_PACK_ALIGNMENT), unpack = glGetInteger(GL_UNPACK_ALIGNMENT);
    private final int[] viewport = new int[4], scissorBox = new int[4], colorMask = new int[4];
    private final float[] clear = new float[4], tint = RenderSystem.getShaderColor().clone();
    private final ShaderInstance shader = RenderSystem.getShader();
    private final int[] units, textures, samplers, logicalTextures;

    private NativeRenderState() {
        glGetIntegerv(GL_COLOR_WRITEMASK, colorMask); glGetIntegerv(GL_VIEWPORT, viewport); glGetIntegerv(GL_SCISSOR_BOX, scissorBox);
        glGetFloatv(GL_COLOR_CLEAR_VALUE, clear);
        int oldUnit = active - GL_TEXTURE0;
        units = oldUnit <= 2 ? new int[]{0, 1, 2} : new int[]{0, 1, 2, oldUnit};
        textures = new int[units.length]; samplers = new int[units.length]; logicalTextures = new int[units.length];
        for (int i = 0; i < units.length; i++) {
            glActiveTexture(GL_TEXTURE0 + units[i]);
            textures[i] = glGetInteger(GL_TEXTURE_BINDING_2D);
            samplers[i] = glGetIntegeri(GL_SAMPLER_BINDING, units[i]);
            logicalTextures[i] = RenderSystem.getShaderTexture(units[i]);
        }
        glActiveTexture(active);
    }

    static NativeRenderState capture() { return new NativeRenderState(); }

    private static void enabled(int cap, boolean value) { if (value) glEnable(cap); else glDisable(cap); }

    @Override public void close() {
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw); glBindFramebuffer(GL_READ_FRAMEBUFFER, read);
        RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        if (scissor) RenderSystem.enableScissor(scissorBox[0], scissorBox[1], scissorBox[2], scissorBox[3]);
        else RenderSystem.disableScissor();
        glScissor(scissorBox[0], scissorBox[1], scissorBox[2], scissorBox[3]); enabled(GL_SCISSOR_TEST, scissor);
        if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
        if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
        if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
        // Force actual state as well: foreign renderers may have bypassed GlStateManager's cache.
        enabled(GL_CULL_FACE, cull); enabled(GL_BLEND, blend); enabled(GL_DEPTH_TEST, depth);
        RenderSystem.depthMask(depthMask); glDepthMask(depthMask);
        RenderSystem.depthFunc(depthFunc); glDepthFunc(depthFunc);
        RenderSystem.blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
        glBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha); glBlendEquationSeparate(eqRgb, eqAlpha);
        RenderSystem.colorMask(colorMask[0] != 0, colorMask[1] != 0, colorMask[2] != 0, colorMask[3] != 0);
        glColorMask(colorMask[0] != 0, colorMask[1] != 0, colorMask[2] != 0, colorMask[3] != 0);
        glClearColor(clear[0], clear[1], clear[2], clear[3]);
        glPixelStorei(GL_PACK_ALIGNMENT, pack); glPixelStorei(GL_UNPACK_ALIGNMENT, unpack);
        for (int i = 0; i < units.length; i++) {
            RenderSystem.activeTexture(GL_TEXTURE0 + units[i]); glActiveTexture(GL_TEXTURE0 + units[i]);
            GlStateManager._bindTexture(textures[i]); glBindTexture(GL_TEXTURE_2D, textures[i]);
            glBindSampler(units[i], samplers[i]); RenderSystem.setShaderTexture(units[i], logicalTextures[i]);
        }
        RenderSystem.activeTexture(active); glActiveTexture(active);
        RenderSystem.setShader(() -> shader); glUseProgram(program);
        RenderSystem.setShaderColor(tint[0], tint[1], tint[2], tint[3]);
        BufferUploader.invalidate(); glBindVertexArray(vao); glBindBuffer(GL_ARRAY_BUFFER, array);
    }
}
