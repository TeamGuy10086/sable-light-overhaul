"""Small private OpenGL context for deterministic material baking/quality previews, not game control."""
import glfw
import numpy as np
from OpenGL.GL import *
from OpenGL.GL.shaders import compileProgram,compileShader
VERT="""#version 330 core
out vec2 coord;
void main(){vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2);coord=p*2.0-1.0;gl_Position=vec4(coord,0,1);}
"""
class Context:
 def __init__(self):
  if not glfw.init():raise RuntimeError('GLFW init failed')
  glfw.window_hint(glfw.VISIBLE,glfw.FALSE);glfw.window_hint(glfw.CONTEXT_VERSION_MAJOR,3);glfw.window_hint(glfw.CONTEXT_VERSION_MINOR,3)
  self.window=glfw.create_window(32,32,'SLO cold smoke offline',None,None)
  if not self.window:raise RuntimeError('OpenGL 3.3 context unavailable')
  glfw.make_context_current(self.window);self.vao=glGenVertexArrays(1);glBindVertexArray(self.vao)
  self.renderer=glGetString(GL_RENDERER).decode();self.fbo=glGenFramebuffers(1);self.target=0
 def program(self,frag):return compileProgram(compileShader(VERT,GL_VERTEX_SHADER),compileShader(frag,GL_FRAGMENT_SHADER))
 def surface(self,w,h):
  if self.target:glDeleteTextures([self.target])
  self.target=glGenTextures(1);glBindTexture(GL_TEXTURE_2D,self.target);glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA32F,w,h,0,GL_RGBA,GL_FLOAT,None)
  glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
  glBindFramebuffer(GL_FRAMEBUFFER,self.fbo);glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,self.target,0)
  assert glCheckFramebufferStatus(GL_FRAMEBUFFER)==GL_FRAMEBUFFER_COMPLETE
  glViewport(0,0,w,h);self.w,self.h=w,h
 def draw(self,program):
  glUseProgram(program);glBindFramebuffer(GL_FRAMEBUFFER,self.fbo);glBindVertexArray(self.vao);glDisable(GL_DEPTH_TEST);glDisable(GL_BLEND);glDrawArrays(GL_TRIANGLES,0,3)
  return np.frombuffer(glReadPixels(0,0,self.w,self.h,GL_RGBA,GL_FLOAT),dtype=np.float32).reshape(self.h,self.w,4).copy()
 def texture(self,pixels,unit):
  a=np.ascontiguousarray(pixels,np.float32);h,w=a.shape[:2];t=glGenTextures(1);glActiveTexture(GL_TEXTURE0+unit);glBindTexture(GL_TEXTURE_2D,t);glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA32F,w,h,0,GL_RGBA,GL_FLOAT,a)
  glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);return t
 def close(self):glfw.destroy_window(self.window);glfw.terminate()
