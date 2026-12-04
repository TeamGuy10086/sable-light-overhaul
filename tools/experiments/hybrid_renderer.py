"""Experimental offscreen hybrid: exact 763 low body plus full-res local detail.
Not wired into the game. A separate RG16F target and one extra card draw.
"""
import ctypes,time
import numpy as np
from PIL import Image
from OpenGL.GL import *
from render_cold_comparison import Renderer,Target,ROOT,ASSET,W,H,VERT,SCREEN,program,uniform,bind,background,nodes,vertices
class Hybrid(Renderer):
 def __init__(self):
  super().__init__();self.cache=None;self.detailTex=0;self.detailFbo=0
  pixels=np.array(Image.open(ROOT/'tools/experiments/assets/cold_detail_noise.png').convert('RGBA'),np.uint8)
  self.detailNoise=glGenTextures(1);bind(2,self.detailNoise);glTexImage2D(GL_TEXTURE_2D,0,GL_RG8,256,256,0,GL_RGBA,GL_UNSIGNED_BYTE,pixels)
  for k,v in [(GL_TEXTURE_MIN_FILTER,GL_LINEAR),(GL_TEXTURE_MAG_FILTER,GL_LINEAR),(GL_TEXTURE_WRAP_S,GL_REPEAT),(GL_TEXTURE_WRAP_T,GL_REPEAT)]:glTexParameteri(GL_TEXTURE_2D,k,v)
  self.detail=program(VERT,(ROOT/'tools/experiments/shaders/cold_detail.frag').read_text(encoding='utf-8-sig'))
  source=(ASSET/'shaders/experimental/smoke_upsample.fsh').read_text()
  source=source.replace('uniform int skipEmpty;','uniform int skipEmpty;\nuniform sampler2D detailTex;\nuniform float detailStrength;')
  end='''
 if(color.a>1e-6){
  vec2 accum=texture(detailTex,uv).rg;
  float n=accum.x/max(accum.y,1e-5);
  float confidence=smoothstep(.005,.06,accum.y);
  float modulation=n*detailStrength*confidence;
  float a=clamp(color.a+modulation*color.a*(1.-color.a)*1.8,0.,1.);
  color.rgb*=mix(1.,1.+modulation*.80,smoothstep(.01,.1,color.a))*a/max(color.a,1e-6);
  color.a=a;
 }
'''
  source=source[:-2]+end+'}\n'
  self.hybridCompose=program(SCREEN,source)
 def draw_cards(self,verts):
  glBindVertexArray(self.vao);glBindBuffer(GL_ARRAY_BUFFER,self.vbo);glBufferData(GL_ARRAY_BUFFER,verts.nbytes,verts,GL_STREAM_DRAW)
  for loc,size,offset in [(0,3,0),(1,2,12),(2,1,20),(3,4,24)]:glEnableVertexAttribArray(loc);glVertexAttribPointer(loc,size,GL_FLOAT,GL_FALSE,40,ctypes.c_void_p(offset))
  glDrawArrays(GL_TRIANGLES,0,len(verts))
 def render_hybrid(self,hybrid,age=2,elevation=25,divisor=8,copies=1,strength=1.,read=True):
  key=(elevation,divisor)
  if self.cache is None or self.cache[0]!=key:
   if self.cache is not None:self.cache[2].close();self.cache[3].close()
   bg,depth,_=background(elevation);self.cache=(key,bg,Target(W,H,bg,depth),Target((W+divisor-1)//divisor,(H+divisor-1)//divisor))
  _,bg,full,low=self.cache
  bind(7,full.colour);glTexSubImage2D(GL_TEXTURE_2D,0,0,0,W,H,GL_RGBA,GL_FLOAT,bg)
  data=nodes(age)
  if copies>1:data=[(n[0]+np.array([(i%2-.5)*12,0,(i//2-.5)*10]),*n[1:]) for i in range(copies) for n in data]
  verts,vp=vertices(data,age,elevation,False)
  queries={};cpu=time.perf_counter()
  def begin(name):
   q=int(glGenQueries(1)[0]);queries[name]=q;glBeginQuery(GL_TIME_ELAPSED,q)
  def end():glEndQuery(GL_TIME_ELAPSED)
  begin('low_body')
  low.use();glDepthMask(GL_TRUE);glClearDepth(1);glClearColor(0,0,0,0);glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT)
  glUseProgram(self.reduce);uniform(self.reduce,'sourceDepth',6);uniform(self.reduce,'factor',divisor);bind(6,full.depth);glBindVertexArray(self.context.vao);glEnable(GL_DEPTH_TEST);glDepthFunc(GL_ALWAYS);glDisable(GL_BLEND);glDrawArrays(GL_TRIANGLES,0,3)
  glClear(GL_COLOR_BUFFER_BIT);glDepthFunc(GL_LEQUAL);glDepthMask(GL_FALSE);glEnable(GL_BLEND);glBlendFuncSeparate(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA,GL_ONE,GL_ONE_MINUS_SRC_ALPHA)
  prog=self.programs[0];glUseProgram(prog);bind(0,self.textures[0])
  for n in ['sloTankSmokeAtlas','sloSmokeAtlas','sloDustColumnAtlas','sloSmokeMask']:uniform(prog,n,0)
  uniform(prog,'sloSmokeEdgeCull',1);uniform(prog,'sloSmokeEdgeThreshold',.016);uniform(prog,'sloSmokeOptions',(1.,0.,1.,1.));glUniformMatrix4fv(glGetUniformLocation(prog,'vp'),1,GL_TRUE,vp.astype(np.float32));self.draw_cards(verts);end()
  detailTex=detailFbo=0
  if hybrid:
   if self.detailTex==0:
    self.detailTex=glGenTextures(1);self.detailFbo=glGenFramebuffers(1);bind(4,self.detailTex);glTexImage2D(GL_TEXTURE_2D,0,GL_RG16F,W,H,0,GL_RG,GL_FLOAT,None)
   detailTex=self.detailTex;detailFbo=self.detailFbo;bind(4,detailTex)
   for k,v in [(GL_TEXTURE_MIN_FILTER,GL_LINEAR),(GL_TEXTURE_MAG_FILTER,GL_LINEAR),(GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE),(GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)]:glTexParameteri(GL_TEXTURE_2D,k,v)
   glBindFramebuffer(GL_FRAMEBUFFER,detailFbo);glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,detailTex,0);glFramebufferTexture2D(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_TEXTURE_2D,full.depth,0);glDrawBuffer(GL_COLOR_ATTACHMENT0);assert glCheckFramebufferStatus(GL_FRAMEBUFFER)==GL_FRAMEBUFFER_COMPLETE
   begin('full_detail');glViewport(0,0,W,H);glClear(GL_COLOR_BUFFER_BIT);glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL);glDepthMask(GL_FALSE);glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE)
   glUseProgram(self.detail);bind(0,self.textures[0]);bind(1,low.colour);bind(2,self.detailNoise);uniform(self.detail,'detailNoise',2);uniform(self.detail,'atlas',0);uniform(self.detail,'bodyTex',1);uniform(self.detail,'ageSeconds',float(age));glUniform2f(glGetUniformLocation(self.detail,'viewport'),W,H);glUniformMatrix4fv(glGetUniformLocation(self.detail,'vp'),1,GL_TRUE,vp.astype(np.float32));self.draw_cards(verts);end()
  begin('compose');full.use();glFramebufferTexture2D(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_TEXTURE_2D,0,0);glDisable(GL_DEPTH_TEST);glDepthMask(GL_FALSE);glBlendFuncSeparate(GL_ONE,GL_ONE_MINUS_SRC_ALPHA,GL_ONE,GL_ONE_MINUS_SRC_ALPHA)
  prog=self.hybridCompose if hybrid else self.compose;glUseProgram(prog)
  bind(0,low.colour);bind(1,low.depth);bind(2,full.depth);bind(3,low.colour)
  for n,u in [('smokeTex',0),('lowDepth',1),('sceneDepth',2),('coverageTex',3)]:uniform(prog,n,u)
  if hybrid:bind(4,detailTex);uniform(prog,'detailTex',4);uniform(prog,'detailStrength',float(strength))
  uniform(prog,'skipEmpty',1);glBindVertexArray(self.context.vao);glDrawArrays(GL_TRIANGLES,0,3);end()
  # CPU submission excludes scene reconstruction/allocation/readback; GPU queries exclude readback.
  cpuSubmit=(time.perf_counter()-cpu)*1000
  times={}
  for k,q in queries.items():
   value=ctypes.c_uint64();glGetQueryObjectui64v(q,GL_QUERY_RESULT,ctypes.byref(value));times[k]=value.value/1e6
  glDeleteQueries(len(queries),list(queries.values()))
  image=None
  if read:image=Image.fromarray(np.uint8(np.clip(np.flipud(full.pixels())[:,:,:3],0,1)*255+.5))
  self.last={'hybrid':hybrid,'age':age,'elevation':elevation,'divisor':divisor,'copies':copies,'puffs':len(data),'gpu_stage_ms':times,'gpu_sum_ms':sum(times.values()),'cpu_submit_ms':cpuSubmit,'draws':4 if hybrid else 3}
  return image

 def close(self):
  if self.cache:self.cache[2].close();self.cache[3].close()
  if self.detailTex:glDeleteTextures([self.detailTex]);glDeleteFramebuffers(1,[self.detailFbo])
  glDeleteTextures([self.detailNoise]);super().close()
