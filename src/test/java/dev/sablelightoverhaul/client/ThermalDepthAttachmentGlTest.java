package dev.sablelightoverhaul.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.lwjgl.opengl.GL;
import org.lwjgl.BufferUtils;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL33.*;
import static org.junit.jupiter.api.Assertions.*;

/** Actual depth comparisons across vanilla, stencil/Veil and renderbuffer storage. */
@EnabledIfSystemProperty(named="slo.nativeStateCheck",matches="true")
class ThermalDepthAttachmentGlTest {
    private static int texture(int format,int external,int type) {
        int id=glGenTextures();glBindTexture(GL_TEXTURE_2D,id);
        glTexImage2D(GL_TEXTURE_2D,0,format,16,16,0,external,type,(java.nio.ByteBuffer)null);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);return id;
    }
    private static int shader(int kind,String source) {
        int s=glCreateShader(kind);glShaderSource(s,source);glCompileShader(s);
        assertEquals(GL_TRUE,glGetShaderi(s,GL_COMPILE_STATUS),glGetShaderInfoLog(s));return s;
    }
    @Test void borrowedDepthRejectsWallsWithoutFormatCopiesOrWorldWrites() {
        assertTrue(glfwInit());glfwWindowHint(GLFW_VISIBLE,GLFW_FALSE);glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,3);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,3);glfwWindowHint(GLFW_OPENGL_PROFILE,GLFW_OPENGL_CORE_PROFILE);
        long window=glfwCreateWindow(16,16,"thermal-depth-test",0,0);assertNotEquals(0,window);
        glfwMakeContextCurrent(window);GL.createCapabilities();
        int v=shader(GL_VERTEX_SHADER,"#version 150\nuniform float z; void main(){vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2);gl_Position=vec4(p*2-1,z,1);}");
        int f=shader(GL_FRAGMENT_SHADER,"#version 150\nout vec4 color;void main(){color=vec4(1);}");
        int program=glCreateProgram();glAttachShader(program,v);glAttachShader(program,f);glLinkProgram(program);
        assertEquals(GL_TRUE,glGetProgrami(program,GL_LINK_STATUS));
        int vao=glGenVertexArrays();glBindVertexArray(vao);glUseProgram(program);glViewport(0,0,16,16);
        try {
            for(int format:new int[]{GL_DEPTH_COMPONENT24,GL_DEPTH_COMPONENT32F,GL_DEPTH24_STENCIL8,GL_DEPTH32F_STENCIL8}) {
                boolean combined=format==GL_DEPTH24_STENCIL8||format==GL_DEPTH32F_STENCIL8;
                int external=combined?GL_DEPTH_STENCIL:GL_DEPTH_COMPONENT;
                int type=format==GL_DEPTH32F_STENCIL8?GL_FLOAT_32_UNSIGNED_INT_24_8_REV:format==GL_DEPTH24_STENCIL8?GL_UNSIGNED_INT_24_8:format==GL_DEPTH_COMPONENT32F?GL_FLOAT:GL_UNSIGNED_INT;
                int depth=texture(format,external,type),a=texture(GL_RGBA8,GL_RGBA,GL_UNSIGNED_BYTE),b=texture(GL_RGBA8,GL_RGBA,GL_UNSIGNED_BYTE);
                int scene=glGenFramebuffers(),mask=glGenFramebuffers();
                glBindFramebuffer(GL_FRAMEBUFFER,scene);glFramebufferTexture(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,a,0);
                glFramebufferTexture(GL_FRAMEBUFFER,combined?GL_DEPTH_STENCIL_ATTACHMENT:GL_DEPTH_ATTACHMENT,depth,0);
                assertEquals(GL_FRAMEBUFFER_COMPLETE,glCheckFramebufferStatus(GL_FRAMEBUFFER));
                glDepthMask(true);glClearDepth(.25);glClear(GL_DEPTH_BUFFER_BIT);
                glBindFramebuffer(GL_FRAMEBUFFER,mask);glFramebufferTexture(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,b,0);
                glEnable(GL_STENCIL_TEST);glStencilFunc(GL_NEVER,1,255);
                try(var borrowed=ThermalDepthAttachment.borrow(scene,mask)) {
                    assertFalse(glIsEnabled(GL_STENCIL_TEST));
                    glBindFramebuffer(GL_FRAMEBUFFER,mask);glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL);glDepthMask(false);
                    for(boolean front:new boolean[]{false,true}) {
                        glClearColor(0,0,0,0);glClear(GL_COLOR_BUFFER_BIT);
                        glUniform1f(glGetUniformLocation(program,"z"),front?-.75f:0);
                        glDrawArrays(GL_TRIANGLES,0,3);
                        var color=BufferUtils.createByteBuffer(4);glReadPixels(8,8,1,1,GL_RGBA,GL_UNSIGNED_BYTE,color);
                        assertEquals(front?255:0,Byte.toUnsignedInt(color.get(0)),"format="+format+" front="+front);
                    }
                    glBindFramebuffer(GL_READ_FRAMEBUFFER,scene);
                    var d=BufferUtils.createFloatBuffer(1);glReadPixels(8,8,1,1,GL_DEPTH_COMPONENT,GL_FLOAT,d);
                    assertEquals(.25f,d.get(0),.00001,"shared scene depth must remain read-only");
                }
                assertTrue(glIsEnabled(GL_STENCIL_TEST));glDisable(GL_STENCIL_TEST);
                glBindFramebuffer(GL_FRAMEBUFFER,mask);
                assertEquals(GL_NONE,glGetFramebufferAttachmentParameteri(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE));
                assertTrue(glIsTexture(depth));assertEquals(GL_NO_ERROR,glGetError());
                glDeleteFramebuffers(scene);glDeleteFramebuffers(mask);glDeleteTextures(depth);glDeleteTextures(a);glDeleteTextures(b);
            }
            // A renderbuffer is borrowed just as safely; no texture-only assumptions.
            int source=glGenFramebuffers(),target=glGenFramebuffers(),rbo=glGenRenderbuffers();
            int c=texture(GL_RGBA8,GL_RGBA,GL_UNSIGNED_BYTE),d=texture(GL_RGBA8,GL_RGBA,GL_UNSIGNED_BYTE);
            glBindRenderbuffer(GL_RENDERBUFFER,rbo);glRenderbufferStorage(GL_RENDERBUFFER,GL_DEPTH24_STENCIL8,16,16);
            glBindFramebuffer(GL_FRAMEBUFFER,source);glFramebufferTexture(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,c,0);
            glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_DEPTH_STENCIL_ATTACHMENT,GL_RENDERBUFFER,rbo);
            glBindFramebuffer(GL_FRAMEBUFFER,target);glFramebufferTexture(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,d,0);
            try(var borrowed=ThermalDepthAttachment.borrow(source,target)){assertEquals(GL_FRAMEBUFFER_COMPLETE,glCheckFramebufferStatus(GL_FRAMEBUFFER));}
            assertTrue(glIsRenderbuffer(rbo));assertEquals(GL_NO_ERROR,glGetError());
            assertThrows(IllegalStateException.class,()->ThermalDepthAttachment.borrow(target,source));
            assertThrows(IllegalStateException.class,()->ThermalDepthAttachment.borrow(source,source));
            glDeleteFramebuffers(source);glDeleteFramebuffers(target);glDeleteRenderbuffers(rbo);glDeleteTextures(c);glDeleteTextures(d);
        } finally {
            glDeleteProgram(program);glDeleteShader(v);glDeleteShader(f);glDeleteVertexArrays(vao);
            glfwDestroyWindow(window);glfwTerminate();
        }
    }
}
