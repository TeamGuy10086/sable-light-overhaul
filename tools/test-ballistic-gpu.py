"""Evaluate the production Flywheel ballistic shader in a hidden OpenGL context."""
from pathlib import Path
import ctypes
import math
import struct
import glfw
from OpenGL.GL import *
from OpenGL.GL.shaders import compileProgram,compileShader

root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/sablelightoverhaul/flywheel/instance'
assert glfw.init()
glfw.window_hint(glfw.VISIBLE,False)
glfw.window_hint(glfw.CONTEXT_VERSION_MAJOR,4);glfw.window_hint(glfw.CONTEXT_VERSION_MINOR,3)
window=glfw.create_window(32,32,'SLO ballistic test',None,None)
assert window
glfw.make_context_current(window)
try:
    common='''#version 430
layout(local_size_x=1) in;
struct FlwInstance {vec4 originLife;vec4 motion;vec4 timing;vec4 style;vec4 color;};
uniform float flw_renderTicks;
const ivec3 flw_renderOrigin=ivec3(0);
const vec3 flw_cameraPos=vec3(20,10,30);
const mat4 flw_viewInverse=mat4(1);
vec4 flw_vertexPos,flw_vertexColor;
vec3 flw_vertexNormal;
vec2 flw_vertexLight;ivec2 flw_vertexOverlay;
layout(std430,binding=0) buffer Result {vec4 position;vec4 normal;vec4 color;vec4 sphere;};
uniform float mode;
'''
    source=(root/'ballistic.vert').read_text().replace('#include "sablelightoverhaul:instance/ballistic_motion.glsl"',(root/'ballistic_motion.glsl').read_text())
    cull=(root/'ballistic_cull.glsl').read_text().replace('#include "sablelightoverhaul:instance/ballistic_motion.glsl"','')
    main='''void main(){
FlwInstance i=FlwInstance(vec4(3,5,7,100),vec4(.4,.9,-.3,.0245),vec4(50,.7,.2,mode),vec4(.3,.8,.45,15728880),vec4(1,.5,.1,1));
flw_vertexPos=vec4(0,0,0,1);flw_vertexNormal=vec3(0,1,0);flw_vertexColor=vec4(1);flw_vertexLight=vec2(0);
flw_instanceVertex(i);position=flw_vertexPos;normal=vec4(flw_vertexNormal,0);color=flw_vertexColor;
vec3 center=vec3(0);float radius=1;flw_transformBoundingSphere(i,center,radius);sphere=vec4(center,radius);
}'''
    program=compileProgram(compileShader(common+source+cull+main,GL_COMPUTE_SHADER))
    glUseProgram(program)
    buffer=glGenBuffers(1);glBindBuffer(GL_SHADER_STORAGE_BUFFER,buffer);glBufferData(GL_SHADER_STORAGE_BUFFER,64,None,GL_DYNAMIC_READ);glBindBufferBase(GL_SHADER_STORAGE_BUFFER,0,buffer)
    uniform=glGetUniformLocation(program,'flw_renderTicks')
    checks=0
    for tick in range(60):
        for partial in [0,.25,.5,.99]:
            t=tick+partial
            glUniform1f(glGetUniformLocation(program,'mode'),0)
            glUniform1f(uniform,51+t);glDispatchCompute(1,1,1);glMemoryBarrier(GL_ALL_BARRIER_BITS);glFinish()
            data=struct.unpack('16f',glGetBufferSubData(GL_SHADER_STORAGE_BUFFER,0,64).tobytes())
            # Compare against an independently integrated CPU gravity trajectory, then interpolate.
            x,y,z=3.,5.,7.;vy=.9
            for n in range(tick):vy-=.0245;x+=.4;y+=vy;z-=.3
            expected=[x+.4*partial,y+(vy-.0245)*partial,z-.3*partial]
            assert max(abs(data[j]-expected[j]) for j in range(3))<.001,(t,list(data),expected)
            assert max(abs(data[j]-data[j+12]) for j in range(3))<.001
            checks+=1
    for mode in [1,2,3,4]:
        glUniform1f(glGetUniformLocation(program,'mode'),mode)
        glUniform1f(uniform,60.5);glDispatchCompute(1,1,1);glMemoryBarrier(GL_ALL_BARRIER_BITS);glFinish()
        data=struct.unpack('16f',glGetBufferSubData(GL_SHADER_STORAGE_BUFFER,0,64).tobytes())
        assert all(math.isfinite(v) for v in data)
        assert abs(sum(data[j]*data[j] for j in range(4,7))-1)<.001
        assert sum((data[j]-data[12+j])**2 for j in range(3))<=data[15]**2
    assert glGetError()==GL_NO_ERROR
    print(f'PASS: {checks} production GPU gravity/interpolation cases, culling and all spark/fragment modes')
finally:
    glfw.destroy_window(window);glfw.terminate()
