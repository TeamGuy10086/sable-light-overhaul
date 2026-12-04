package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.lwjgl.opengl.GL;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL33.*;
import static org.junit.jupiter.api.Assertions.*;

/** Explicit hidden-context test: run with the native-test init script, never create a game window. */
@EnabledIfSystemProperty(named = "slo.nativeStateCheck", matches = "true")
class NativeRenderStateGlTest {
    private static String ints(int name, int count) {
        int[] values = new int[count]; glGetIntegerv(name, values); return Arrays.toString(values);
    }
    private static Map<String, String> snapshot() {
        Map<String, String> s = new LinkedHashMap<>();
        for (int prop : new int[]{GL_DRAW_FRAMEBUFFER_BINDING, GL_READ_FRAMEBUFFER_BINDING, GL_CURRENT_PROGRAM,
            GL_VERTEX_ARRAY_BINDING, GL_ARRAY_BUFFER_BINDING, GL_ACTIVE_TEXTURE, GL_DEPTH_FUNC, GL_DEPTH_WRITEMASK,
            GL_BLEND_SRC_RGB, GL_BLEND_DST_RGB, GL_BLEND_SRC_ALPHA, GL_BLEND_DST_ALPHA,
            GL_BLEND_EQUATION_RGB, GL_BLEND_EQUATION_ALPHA, GL_PACK_ALIGNMENT, GL_UNPACK_ALIGNMENT})
            s.put("p" + prop, Integer.toString(glGetInteger(prop)));
        for (int cap : new int[]{GL_BLEND, GL_CULL_FACE, GL_DEPTH_TEST, GL_SCISSOR_TEST})
            s.put("cap" + cap, Boolean.toString(glIsEnabled(cap)));
        for (int prop : new int[]{GL_VIEWPORT, GL_SCISSOR_BOX, GL_COLOR_WRITEMASK}) s.put("v" + prop, ints(prop, 4));
        float[] c = new float[4]; glGetFloatv(GL_COLOR_CLEAR_VALUE, c); s.put("clear", Arrays.toString(c));
        s.put("tint", Arrays.toString(RenderSystem.getShaderColor()));
        int active = glGetInteger(GL_ACTIVE_TEXTURE);
        for (int unit : new int[]{0, 1, 2, 7}) {
            glActiveTexture(GL_TEXTURE0 + unit);
            s.put("tex" + unit, glGetInteger(GL_TEXTURE_BINDING_2D) + "/" + glGetIntegeri(GL_SAMPLER_BINDING, unit)
                + "/" + RenderSystem.getShaderTexture(unit));
        }
        glActiveTexture(active); return s;
    }

    private static int program() {
        int v = glCreateShader(GL_VERTEX_SHADER), f = glCreateShader(GL_FRAGMENT_SHADER), p = glCreateProgram();
        glShaderSource(v, "#version 330 core\nvoid main(){gl_Position=vec4(0);}"); glCompileShader(v);
        glShaderSource(f, "#version 330 core\nout vec4 c;void main(){c=vec4(1);}"); glCompileShader(f);
        glAttachShader(p, v); glAttachShader(p, f); glLinkProgram(p);
        assertEquals(GL_TRUE, glGetProgrami(p, GL_LINK_STATUS), glGetProgramInfoLog(p));
        glDeleteShader(v); glDeleteShader(f); return p;
    }

    @Test void restoresActualGlAndCachesOnNormalAndExceptionalExit() {
        assertTrue(glfwInit()); glfwDefaultWindowHints(); glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3); glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);
        long window = glfwCreateWindow(16, 16, "SLO native-state hidden check", 0, 0);
        assertNotEquals(0, window); glfwMakeContextCurrent(window); GL.createCapabilities();
        if (!RenderSystem.isOnRenderThread()) RenderSystem.initRenderThread();
        int p = program(), other = program(), draw = glGenFramebuffers(), read = glGenFramebuffers();
        int vao = glGenVertexArrays(), buffer = glGenBuffers(), texture = glGenTextures(), sampler = glGenSamplers();
        try {
            for (boolean fail : new boolean[]{false, true}) {
                glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw); glBindFramebuffer(GL_READ_FRAMEBUFFER, read);
                glBindVertexArray(vao); glBindBuffer(GL_ARRAY_BUFFER, buffer); glUseProgram(p);
                if (fail) { RenderSystem.disableBlend(); RenderSystem.enableCull(); RenderSystem.enableDepthTest(); }
                else { RenderSystem.enableBlend(); RenderSystem.disableCull(); RenderSystem.disableDepthTest(); }
                RenderSystem.depthMask(fail); RenderSystem.depthFunc(GL_GREATER);
                RenderSystem.blendFuncSeparate(GL_DST_ALPHA, GL_ONE_MINUS_SRC_COLOR, GL_ONE, GL_ZERO);
                glBlendEquationSeparate(GL_FUNC_REVERSE_SUBTRACT, GL_MAX);
                glEnable(GL_SCISSOR_TEST); glScissor(2, 3, 7, 9); RenderSystem.viewport(3, 5, 31, 27);
                glPixelStorei(GL_PACK_ALIGNMENT, 8); glPixelStorei(GL_UNPACK_ALIGNMENT, 2);
                glClearColor(.1f, .2f, .3f, .4f); RenderSystem.setShaderColor(.7f, .6f, .5f, .4f);
                RenderSystem.colorMask(true, false, true, false);
                for (int unit : new int[]{0, 1, 2, 7}) {
                    RenderSystem.activeTexture(GL_TEXTURE0 + unit); glActiveTexture(GL_TEXTURE0 + unit);
                    GlStateManager._bindTexture(texture); glBindTexture(GL_TEXTURE_2D, texture);
                    glBindSampler(unit, sampler); RenderSystem.setShaderTexture(unit, texture);
                }
                Map<String, String> before = snapshot();
                try {
                    try (var state = NativeRenderState.capture()) {
                        glBindFramebuffer(GL_FRAMEBUFFER, 0); glBindVertexArray(0); glBindBuffer(GL_ARRAY_BUFFER, 0);
                        glUseProgram(other); RenderSystem.viewport(0, 0, 16, 16);
                        RenderSystem.disableBlend(); glDisable(GL_CULL_FACE); glEnable(GL_DEPTH_TEST);
                        RenderSystem.depthMask(!fail); RenderSystem.depthFunc(GL_ALWAYS);
                        glBlendFuncSeparate(GL_ONE, GL_ONE, GL_ZERO, GL_ONE); glBlendEquation(GL_FUNC_ADD);
                        glDisable(GL_SCISSOR_TEST); glScissor(0, 0, 1, 1); glColorMask(false, true, false, true);
                        glClearColor(1, 0, 0, 1); RenderSystem.setShaderColor(1, 1, 1, 1);
                        glPixelStorei(GL_PACK_ALIGNMENT, 1); glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
                        for (int unit : new int[]{0, 1, 2, 7}) {
                            glActiveTexture(GL_TEXTURE0 + unit); glBindTexture(GL_TEXTURE_2D, 0);
                            glBindSampler(unit, 0); RenderSystem.setShaderTexture(unit, 0);
                        }
                        if (fail) throw new IllegalStateException("simulated draw failure");
                    }
                } catch (IllegalStateException expected) { assertTrue(fail); }
                assertEquals(before, snapshot(), "state leak on " + (fail ? "exception" : "normal") + " path");
                RenderSystem.disableScissor(); assertFalse(glIsEnabled(GL_SCISSOR_TEST), "scissor cache must agree with GL");
                RenderSystem.depthMask(!fail); assertEquals(!fail, glGetBoolean(GL_DEPTH_WRITEMASK));
                if (fail) { RenderSystem.enableBlend(); assertTrue(glIsEnabled(GL_BLEND)); }
                else { RenderSystem.disableBlend(); assertFalse(glIsEnabled(GL_BLEND)); }
                RenderSystem.activeTexture(GL_TEXTURE7); GlStateManager._bindTexture(0);
                assertEquals(0, glGetInteger(GL_TEXTURE_BINDING_2D), "texture cache must agree with GL");
                assertEquals(GL_NO_ERROR, glGetError());
            }
        } finally {
            glBindFramebuffer(GL_FRAMEBUFFER, 0); glUseProgram(0); glBindVertexArray(0); glBindBuffer(GL_ARRAY_BUFFER, 0);
            glDeleteFramebuffers(draw); glDeleteFramebuffers(read); glDeleteVertexArrays(vao); glDeleteBuffers(buffer);
            glDeleteTextures(texture); glDeleteSamplers(sampler); glDeleteProgram(p); glDeleteProgram(other);
            glfwDestroyWindow(window); glfwTerminate();
        }
    }
}
