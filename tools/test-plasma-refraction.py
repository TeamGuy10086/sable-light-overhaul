"""Compile and execute the production Photon field in a hidden OpenGL context."""
from pathlib import Path
import ctypes
import glfw
from OpenGL.GL import *
from OpenGL.GL.shaders import compileProgram, compileShader

root=Path(__file__).resolve().parents[1]
assert glfw.init()
glfw.window_hint(glfw.VISIBLE,glfw.FALSE)
glfw.window_hint(glfw.CONTEXT_VERSION_MAJOR,3)
glfw.window_hint(glfw.CONTEXT_VERSION_MINOR,3)
w=glfw.create_window(16,16,'SLO plasma check',None,None)
assert w
glfw.make_context_current(w)
try:
    volume=(root/'patch/source/slo_plasma_volume.glsl').read_text(encoding='utf-8')
    field=(root/'patch/source/slo_plasma_refraction.glsl').read_text(encoding='utf-8')
    shader=compileProgram(compileShader('''#version 330
void main(){vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2);gl_Position=vec4(p*2.0-1.0,0,1);}''',GL_VERTEX_SHADER),compileShader('''#version 330
uniform mat4 gbufferModelView;
uniform vec4 sloPlasmaExtinction;
uniform vec3 TestRay;
uniform float TestScene;
uniform vec4 Source, Beam, Phase;
out vec4 result;
'''+volume+'\n'+field+'''
void main(){float hit;vec2 shift=slo_plasma_refract(normalize(TestRay),TestScene,Source,Beam,Phase,0,hit);result=vec4(shift,0,1);}''',GL_FRAGMENT_SHADER))
    vao=glGenVertexArrays(1);glBindVertexArray(vao)
    texture=glGenTextures(1);glBindTexture(GL_TEXTURE_2D,texture)
    glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA32F,16,16,0,GL_RGBA,GL_FLOAT,None)
    fbo=glGenFramebuffers(1);glBindFramebuffer(GL_FRAMEBUFFER,fbo)
    glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,texture,0)
    assert glCheckFramebufferStatus(GL_FRAMEBUFFER)==GL_FRAMEBUFFER_COMPLETE
    glViewport(0,0,16,16);glUseProgram(shader)
    def u(name):return glGetUniformLocation(shader,name)
    glUniformMatrix4fv(u('gbufferModelView'),1,GL_FALSE,(ctypes.c_float*16)(1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1))
    glUniform4f(u('Source'),0,0,10,10);glUniform4f(u('Beam'),1,0,0,4)
    glUniform4f(u('Phase'),0,.5,0,0)
    def sample(ray=(4,.8,10),scene=1000,distortion=1,extinction=0):
        glUniform3f(u('TestRay'),*ray);glUniform1f(u('TestScene'),scene)
        glUniform4f(u('sloPlasmaColor0'),1,0,0,1+distortion)
        glUniform4f(u('sloPlasmaExtinction'),extinction,0,0,0)
        glDrawArrays(GL_TRIANGLES,0,3)
        value=(ctypes.c_float*4)();glReadPixels(8,8,1,1,GL_RGBA,GL_FLOAT,value)
        return tuple(value[:2])
    def energy(v):return sum(x*x for x in v)
    active=sample();assert energy(active)>1e-4,active
    assert energy(sample(distortion=0))<1e-10
    assert energy(sample(scene=5))<1e-10
    assert energy(sample(ray=(4,10,10)))<1e-10
    assert energy(sample(ray=(-4,-.8,-10)))<1e-10
    assert energy(sample(extinction=1))<1e-10
    glUniform4f(u('Phase'),1,2,0,0)
    moved=sample();assert energy(tuple(a-b for a,b in zip(active,moved)))>1e-4
    assert glGetError()==GL_NO_ERROR
    print('PASS: production GLSL local refraction, flowing phase, foreground/behind-camera rejection, disabled/shutdown zero')
finally:
    glfw.destroy_window(w);glfw.terminate()
