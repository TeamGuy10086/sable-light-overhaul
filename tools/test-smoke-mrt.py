"""Hidden OpenGL smoke MRT contract test; does not open or modify a Minecraft instance."""
from pathlib import Path
import ctypes
import glfw
from OpenGL.GL import *
from OpenGL.GL.shaders import compileProgram, compileShader

ROOT = Path(__file__).resolve().parents[1]
assert glfw.init(), "GLFW unavailable"
glfw.window_hint(glfw.VISIBLE, False)
glfw.window_hint(glfw.CONTEXT_VERSION_MAJOR, 3)
glfw.window_hint(glfw.CONTEXT_VERSION_MINOR, 3)
window = glfw.create_window(64, 64, "SLO smoke test", None, None)
assert window
glfw.make_context_current(window)
vao = glGenVertexArrays(1)
glBindVertexArray(vao)

def texture(size, depth=False, fill=None):
    value = glGenTextures(1)
    glBindTexture(GL_TEXTURE_2D, value)
    glTexImage2D(GL_TEXTURE_2D, 0, GL_DEPTH_COMPONENT32F if depth else GL_RGBA16F,
                 size, size, 0, GL_DEPTH_COMPONENT if depth else GL_RGBA, GL_FLOAT, fill)
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST)
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST)
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
    return value

try:
    base = ROOT / "src/main/resources/assets/sablelightoverhaul/shaders/experimental"
    vertex = (base / "smoke_fullscreen.vsh").read_text()
    upsample = compileProgram(compileShader(vertex, GL_VERTEX_SHADER),
                              compileShader((base / "smoke_upsample.fsh").read_text(), GL_FRAGMENT_SHADER))
    # Compile the exact pixel-coordinate macro emitted into both supported pack adapters.
    fragment = '''#version 330
uniform vec2 sloSmokePixelScale;
#define gl_FragCoord vec4(gl_FragCoord.xy * max(sloSmokePixelScale, vec2(1.0)), gl_FragCoord.zw)
layout(location=0) out vec4 color;
layout(location=1) out vec4 coverage;
void main(){color=vec4(1,0,0,.5);coverage=vec4(.5,gl_FragCoord.x*.5,0,.5);}
'''
    program = compileProgram(compileShader(vertex, GL_VERTEX_SHADER), compileShader(fragment, GL_FRAGMENT_SHADER))
    fbo = glGenFramebuffers(1)
    glBindFramebuffer(GL_FRAMEBUFFER, fbo)
    low = [texture(4), texture(4)]
    for i, value in enumerate(low):
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0+i, GL_TEXTURE_2D, value, 0)
    glDrawBuffers(2, [GL_COLOR_ATTACHMENT0, GL_COLOR_ATTACHMENT1])
    assert glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE
    glViewport(0, 0, 4, 4)
    glUseProgram(program)
    glUniform2f(glGetUniformLocation(program, "sloSmokePixelScale"), 16, 16)
    for i in range(2): glClearBufferfv(GL_COLOR, i, [0, 0, 0, 0])
    glEnablei(GL_BLEND, 0)
    glEnablei(GL_BLEND, 1)
    glBlendFuncSeparatei(0, GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
    glBlendFuncSeparatei(1, GL_ONE, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
    glDrawArrays(GL_TRIANGLES, 0, 3)
    glDrawArrays(GL_TRIANGLES, 0, 3)
    glReadBuffer(GL_COLOR_ATTACHMENT0)
    color = (ctypes.c_float*4)()
    glReadPixels(0, 0, 1, 1, GL_RGBA, GL_FLOAT, color)
    assert abs(color[0]-.75)<.002 and abs(color[3]-.75)<.002, list(color)
    glReadBuffer(GL_COLOR_ATTACHMENT1)
    glReadPixels(0, 0, 1, 1, GL_RGBA, GL_FLOAT, color)
    assert abs(color[0]-.75)<.002 and abs(color[1]-6)<.01, list(color)
    # Actual depth-aware upsampler must preserve smoke/coverage at 1/16 and compose premultiplied OVER.
    scene = texture(64, True, (ctypes.c_float*(64*64))(*([.5]*(64*64))))
    low_depth = texture(4, True, (ctypes.c_float*16)(*([.5]*16)))
    destination = texture(64)
    result_fbo = glGenFramebuffers(1)
    glBindFramebuffer(GL_FRAMEBUFFER, result_fbo)
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, destination, 0)
    glDrawBuffer(GL_COLOR_ATTACHMENT0)
    glReadBuffer(GL_COLOR_ATTACHMENT0)
    glViewport(0, 0, 64, 64)
    glUseProgram(upsample)
    for unit, (name, value) in enumerate(zip(("smokeTex","lowDepth","sceneDepth"),(low[0],low_depth,scene))):
        glActiveTexture(GL_TEXTURE0+unit); glBindTexture(GL_TEXTURE_2D,value)
        glUniform1i(glGetUniformLocation(upsample,name),unit)
    glUniform1i(glGetUniformLocation(upsample,"skipEmpty"),1)
    glClearBufferfv(GL_COLOR,0,[0,.4,0,1])
    glEnablei(GL_BLEND,0)
    glBlendFuncSeparatei(0,GL_ONE,GL_ONE_MINUS_SRC_ALPHA,GL_ONE,GL_ONE_MINUS_SRC_ALPHA)
    glDrawArrays(GL_TRIANGLES,0,3)
    glReadPixels(32,32,1,1,GL_RGBA,GL_FLOAT,color)
    assert abs(color[0]-.75)<.003 and abs(color[1]-.1)<.003 and abs(color[3]-1)<.003,list(color)
    # Auxiliary outputs may intentionally be zero with blending off. Their write support
    # must come from smoke coverage, not their own alpha, or stale material data survives.
    empty = texture(4, False, (ctypes.c_float*64)(*([0]*64)))
    glActiveTexture(GL_TEXTURE1);glBindTexture(GL_TEXTURE_2D,low_depth)
    glActiveTexture(GL_TEXTURE2);glBindTexture(GL_TEXTURE_2D,scene)
    glActiveTexture(GL_TEXTURE0);glBindTexture(GL_TEXTURE_2D,empty)
    glActiveTexture(GL_TEXTURE3);glBindTexture(GL_TEXTURE_2D,low[0])
    glUniform1i(glGetUniformLocation(upsample,"coverageTex"),3)
    glUniform1i(glGetUniformLocation(upsample,"skipEmpty"),2)
    glClearBufferfv(GL_COLOR,0,[0,.4,0,1]);glDisablei(GL_BLEND,0)
    glDrawArrays(GL_TRIANGLES,0,3);glReadPixels(32,32,1,1,GL_RGBA,GL_FLOAT,color)
    assert all(abs(v)<.001 for v in color),list(color)
    glBindTexture(GL_TEXTURE_2D,empty)
    glClearBufferfv(GL_COLOR,0,[0,.4,0,1]);glDrawArrays(GL_TRIANGLES,0,3)
    glReadPixels(32,32,1,1,GL_RGBA,GL_FLOAT,color)
    assert abs(color[1]-.4)<.002 and abs(color[3]-1)<.002,list(color)
    assert glGetError()==GL_NO_ERROR
    print("PASS: real OpenGL MRT straight/premultiplied accumulation, full pixel coordinates, 1/16 upsample and OVER")
finally:
    glfw.destroy_window(window)
    glfw.terminate()
