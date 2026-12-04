"""Offscreen exact shared-material + production smoke depth reduce/upsample A/B.
Source-derived equal world nodes, neutral light, no Minecraft/Photon global lighting or bloom.
"""
from pathlib import Path
import ctypes,subprocess,json,math,hashlib
import numpy as np
from PIL import Image,ImageDraw,ImageFont
from OpenGL.GL import *
from OpenGL.GL.shaders import compileProgram,compileShader
from offscreen_gl import Context
ROOT=Path(__file__).resolve().parents[2];OUT=ROOT/'build/cold-smoke-experiment';OUT.mkdir(parents=True,exist_ok=True)
ASSET=ROOT/'src/main/resources/assets/sablelightoverhaul';FONT='C:/Windows/Fonts/msyh.ttc';BOLD='C:/Windows/Fonts/msyhbd.ttc'
W,H=1920,1080;NEAR,FAR=.1,512.
VERT='''#version 330 core
layout(location=0)in vec3 position;layout(location=1)in vec2 material;layout(location=2)in float seed;layout(location=3)in vec4 tint;
uniform mat4 vp;out vec2 materialPos;flat out float materialSeed;out vec4 materialTint;
void main(){gl_Position=vp*vec4(position,1);materialPos=material;materialSeed=seed;materialTint=tint;}
'''
SCREEN='''#version 330 core
out vec2 uv;void main(){vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2);uv=p;gl_Position=vec4(p*2.-1.,0,1);}
'''
def program(v,f):return compileProgram(compileShader(v,GL_VERTEX_SHADER),compileShader(f,GL_FRAGMENT_SHADER))
def uniform(p,n,value):
 loc=glGetUniformLocation(p,n)
 if loc<0:return
 if isinstance(value,int):glUniform1i(loc,value)
 elif isinstance(value,tuple):glUniform4f(loc,*value)
 else:glUniform1f(loc,value)
def bind(unit,tex):glActiveTexture(GL_TEXTURE0+unit);glBindTexture(GL_TEXTURE_2D,tex)
class Target:
 def __init__(self,w,h,colour=None,depth=None):
  self.w,self.h=w,h;self.fbo=glGenFramebuffers(1);glBindFramebuffer(GL_FRAMEBUFFER,self.fbo)
  self.colour=glGenTextures(1);bind(12,self.colour);glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA32F,w,h,0,GL_RGBA,GL_FLOAT,colour)
  for k,v in [(GL_TEXTURE_MIN_FILTER,GL_LINEAR),(GL_TEXTURE_MAG_FILTER,GL_LINEAR),(GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE),(GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)]:glTexParameteri(GL_TEXTURE_2D,k,v)
  glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,self.colour,0)
  self.depth=glGenTextures(1);bind(12,self.depth);glTexImage2D(GL_TEXTURE_2D,0,GL_DEPTH_COMPONENT32F,w,h,0,GL_DEPTH_COMPONENT,GL_FLOAT,depth)
  for k,v in [(GL_TEXTURE_MIN_FILTER,GL_NEAREST),(GL_TEXTURE_MAG_FILTER,GL_NEAREST),(GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE),(GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)]:glTexParameteri(GL_TEXTURE_2D,k,v)
  glFramebufferTexture2D(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_TEXTURE_2D,self.depth,0);glDrawBuffer(GL_COLOR_ATTACHMENT0)
  assert glCheckFramebufferStatus(GL_FRAMEBUFFER)==GL_FRAMEBUFFER_COMPLETE
 def use(self):glBindFramebuffer(GL_FRAMEBUFFER,self.fbo);glViewport(0,0,self.w,self.h)
 def pixels(self):self.use();return np.frombuffer(glReadPixels(0,0,self.w,self.h,GL_RGBA,GL_FLOAT),np.float32).reshape(self.h,self.w,4).copy()
 def close(self):glDeleteFramebuffers(1,[self.fbo]);glDeleteTextures([self.colour,self.depth])
def camera(elevation):
 e,a=np.radians([elevation,25]);target=np.array([0.,8.,0.]);eye=target+105*np.array([np.cos(e)*np.sin(a),np.sin(e),np.cos(e)*np.cos(a)])
 f=(target-eye);f/=np.linalg.norm(f);r=np.cross(f,[0,1,0]);r/=np.linalg.norm(r);up=np.cross(r,f)
 view=np.eye(4);view[0,:3]=r;view[1,:3]=up;view[2,:3]=-f;view[:3,3]=-view[:3,:3]@eye
 focal=1/np.tan(np.radians(50)/2);proj=np.zeros((4,4));proj[0,0]=focal/(W/H);proj[1,1]=focal;proj[2,2]=-(FAR+NEAR)/(FAR-NEAR);proj[2,3]=-2*FAR*NEAR/(FAR-NEAR);proj[3,2]=-1
 return eye,f,r,up,proj@view

def background(elevation):
 eye,f,r,up,vp=camera(elevation);yy,xx=np.mgrid[:H,:W].astype(np.float32);focal=H/2/np.tan(np.radians(50)/2)
 ray=f+((xx-W/2)/focal)[:,:,None]*r+((yy-H/2)/focal)[:,:,None]*up
 t=np.divide(-eye[1],ray[:,:,1],out=np.full((H,W),1e8),where=np.abs(ray[:,:,1])>1e-6);good=(t>0)&(t<FAR)
 point=eye+ray*t[:,:,None];check=(np.floor(point[:,:,0]/4)+np.floor(point[:,:,2]/4))%2
 rgb=np.where(check[:,:,None]>0,np.array([.49,.51,.50]),np.array([.59,.61,.59]));rgb=np.where(good[:,:,None],rgb,np.array([.64,.70,.77]))
 depth=np.where(good,FAR/(FAR-NEAR)-(FAR*NEAR)/(FAR-NEAR)/np.maximum(t,1e-5),1).astype(np.float32)
 return np.concatenate([rgb,np.ones((H,W,1))],axis=2).astype(np.float32),depth,(eye,f,r,up,vp)
# Fixed main-cold node geometry/motion from 763's source/current settings, shared between both materials.
CFG=json.loads((Path(__file__).parent/'cold-scene-config.json').read_text(encoding='utf-8'))
def nodes(age,power=20):
 rng=np.random.default_rng(524);scale=math.sqrt(power/3);factor=.6+.4*np.clip((power-6)/18,0,1);count=math.ceil(CFG['smokeCount']*factor);shoulders=max(1,(count+2)//3);turn=rng.random()*2*np.pi;result=[]
 for i in range(count):
  sh=i<shoulders;n=shoulders if sh else count-shoulders;idx=i if sh else i-shoulders
  a=turn+2*np.pi*((idx+.8*rng.random())/n+(.07 if sh else 0));axis=np.array([np.cos(a),0,np.sin(a)])
  radius=scale*CFG['smokeRadius']*(2.7+rng.random() if sh else 2.05+1.05*rng.random());birth=scale*(.2+.75*rng.random() if sh else .8+.75*rng.random())
  distance=scale*CFG['smokeSpread']*(1+1.25*rng.random() if sh else 2.9+2.6*rng.random());lift=scale*CFG['smokeRise']*(1.45 if sh else .55)*(.6+rng.random())
  y=radius*(.35+.29*rng.random() if sh else .32+.25*rng.random());life=int(CFG['smokeTicks']*(.82+.34*rng.random()));seed=int(rng.integers(64));roll=float(rng.random()*6.28)
  p=age*20/life
  if p>=1:continue
  radial=-.74*np.expm1(-3*CFG['smokePushSpeed']*age)-.26*np.expm1(-.65*CFG['smokePushSpeed']*age);rise=-np.expm1(-.98*max(0,age-.12))
  pos=axis*(birth+distance*radial)+np.array([0,y+lift*rise,0]);size=radius*(1+CFG['smokeExpansion']*(1-(1-p)**2))*.8
  t=np.clip((p-CFG['smokeFadeStart'])/(1-CFG['smokeFadeStart']),0,1);alpha=CFG['smokeOpacity']*(1-t*t*(3-2*t))
  # Integrated signed roll, same slowing time law as ImpactExplosionSmoke.render().
  spin=(.12+.14*((seed*37%64)/63))*(-1 if seed&1 else 1)
  roll+=spin*-math.expm1(-1.05*p)*life/(1.05*20)
  result.append((pos,size,.88,seed,roll,alpha))
 return result

def vertices(data,age,elevation,experimental):
 eye,f,right,up,vp=camera(elevation);v=[]
 for pos,size,aspect,seed,roll,alpha in sorted(data,key=lambda q:(q[0]-eye)@f,reverse=True):
  r=(right*np.cos(roll)+up*np.sin(roll))*size;u=(-right*np.sin(roll)+up*np.cos(roll))*size*aspect
  band=2.
  if experimental:
   rate=.65+.20*(seed/63);q=np.clip(np.floor(15*32*-np.expm1(-age*rate)+.5),0,480);band=8+4*q+2
  corners=[]
  for x,y in [(1,-1),(1,1),(-1,1),(-1,-1)]:corners.append([*(pos+r*x+u*y),x*.8,y*.8+band,-64-seed,0x41/255,0x43/255,0x47/255,alpha])
  for i in [0,1,2,0,2,3]:v.append(corners[i])
 return np.array(v,np.float32),vp
class Renderer:
 def __init__(self):
  self.context=Context();self.vao=glGenVertexArrays(1);self.vbo=glGenBuffers(1)
  baseline=subprocess.check_output(['git','show','milestone/0.1.763:src/main/resources/assets/sablelightoverhaul/shaders/include/slo_smoke.glsl'],cwd=ROOT).decode()
  new=(ASSET/'shaders/include/slo_smoke.glsl').read_text(encoding='utf-8');self.sources=[baseline,new]
  suffix='\nin vec2 materialPos;flat in float materialSeed;in vec4 materialTint;out vec4 color;\nvoid main(){color=slo_smoke_tinted(materialPos,materialSeed,materialTint);if(color.a<.002)discard;}\n'
  self.programs=[program(VERT,'#version 330 core\n'+s+suffix) for s in self.sources]
  self.textures=[]
  for name in ['tank_smoke.png','cold_smoke_evolution.png']:
   pix=np.array(Image.open(ASSET/'textures/effect'/name).convert('RGBA'),np.float32)/255;self.textures.append(self.context.texture(pix,0))
  self.reduce=program(SCREEN,(ASSET/'shaders/experimental/smoke_reduce.fsh').read_text());self.compose=program(SCREEN,(ASSET/'shaders/experimental/smoke_upsample.fsh').read_text())
  self.records=[]
 def render(self,experimental,age,elevation,divisor,power=20,frozen_geometry_age=None,new_shader_legacy=False,edge_cull=True,opacity_scale=1.):
  bg,depth,_=background(elevation);data=nodes(age if frozen_geometry_age is None else frozen_geometry_age,power);data=[(*n[:-1],n[-1]*opacity_scale) for n in data];full=Target(W,H,bg,depth);low=Target((W+divisor-1)//divisor,(H+divisor-1)//divisor)
  low.use();glClearDepth(1);glDepthMask(GL_TRUE);glClearColor(0,0,0,0);glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT)
  glUseProgram(self.reduce);uniform(self.reduce,'sourceDepth',6);uniform(self.reduce,'factor',divisor);bind(6,full.depth);glBindVertexArray(self.context.vao);glEnable(GL_DEPTH_TEST);glDepthFunc(GL_ALWAYS);glDisable(GL_BLEND);glDrawArrays(GL_TRIANGLES,0,3)
  glClear(GL_COLOR_BUFFER_BIT);glDepthFunc(GL_LEQUAL);glDepthMask(GL_FALSE);glEnable(GL_BLEND);glBlendFuncSeparate(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA,GL_ONE,GL_ONE_MINUS_SRC_ALPHA)
  prog=self.programs[1 if new_shader_legacy else int(experimental)];glUseProgram(prog);bind(0,self.textures[int(experimental)])
  for n in ['sloTankSmokeAtlas','sloSmokeAtlas','sloDustColumnAtlas','sloSmokeMask']:uniform(prog,n,0)
  uniform(prog,'sloSmokeEdgeCull',int(edge_cull));uniform(prog,'sloSmokeEdgeThreshold',.016);uniform(prog,'sloSmokeOptions',(1.,0.,1.,1.))
  verts,vp=vertices(data,age,elevation,experimental);glUniformMatrix4fv(glGetUniformLocation(prog,'vp'),1,GL_TRUE,vp.astype(np.float32))
  glBindVertexArray(self.vao);glBindBuffer(GL_ARRAY_BUFFER,self.vbo);glBufferData(GL_ARRAY_BUFFER,verts.nbytes,verts,GL_STREAM_DRAW)
  for loc,size,offset in [(0,3,0),(1,2,12),(2,1,20),(3,4,24)]:glEnableVertexAttribArray(loc);glVertexAttribPointer(loc,size,GL_FLOAT,GL_FALSE,40,ctypes.c_void_p(offset))
  query=glGenQueries(1);glBeginQuery(GL_SAMPLES_PASSED,int(query[0]))
  glDrawArrays(GL_TRIANGLES,0,len(verts));glEndQuery(GL_SAMPLES_PASSED)
  surviving=int(glGetQueryObjectuiv(int(query[0]),GL_QUERY_RESULT));glDeleteQueries(1,query)
  # Same production bilateral depth-aware upsample, onto the exact same full-size scene.
  full.use();glFramebufferTexture2D(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_TEXTURE_2D,0,0);glDisable(GL_DEPTH_TEST);glDepthMask(GL_FALSE);glBlendFuncSeparate(GL_ONE,GL_ONE_MINUS_SRC_ALPHA,GL_ONE,GL_ONE_MINUS_SRC_ALPHA)
  glUseProgram(self.compose);bind(0,low.colour);bind(1,low.depth);bind(2,full.depth);bind(3,low.colour)
  for n,u in [('smokeTex',0),('lowDepth',1),('sceneDepth',2),('coverageTex',3)]:uniform(self.compose,n,u)
  uniform(self.compose,'skipEmpty',1);glBindVertexArray(self.context.vao);glDrawArrays(GL_TRIANGLES,0,3)
  pixels=np.flipud(full.pixels())[:,:,:3];img=Image.fromarray(np.uint8(np.clip(pixels,0,1)*255+.5));full.close();low.close()
  self.records.append({'experimental':experimental,'age':age,'elevation':elevation,'divisor':divisor,'puffs':len(data),'vertices':len(verts),'material_draws':1,'new_samplers':0,'surviving_fragment_samples':surviving,'edge_cull':edge_cull,'opacity_scale':opacity_scale})
  return img
 def close(self):self.context.close()

def font(n,b=False):return ImageFont.truetype(BOLD if b else FONT,n)
def text(im,xy,t,n=25,c='#dce5f2',b=False):ImageDraw.Draw(im).text(xy,t,font=font(n,b),fill=c)
def main():
 renderer=Renderer();bg='#111a29';pairs=[]
 for divisor in [1,4,8]:
  pair=[]
  for exp in [False,True]:
   im=renderer.render(exp,2,25,divisor);name=f'{"exp1" if exp else "763"}-t2-side-div{divisor}.png';im.save(OUT/name);pair.append(im)
  pairs.append(pair)
 board=Image.new('RGB',(1760,1710),bg);text(board,(32,18),'主冷烟 A/B：相同节点、运动、烟龄和离屏管线',34,b=True)
 text(board,(32,72),'真实共享 GLSL＋生产深度缩减／上采样；中性光照，无 Photon 全局光照／泛光',21,c='#aebed3')
 text(board,(32,114),'763：静态缓存冷烟',25,c='#eab375',b=True);text(board,(912,114),'实验：连贯演化＋大块明暗',25,c='#74d8cc',b=True)
 for i,(div,pair) in enumerate(zip([1,4,8],pairs)):
  y=160+i*495
  for col,im in enumerate(pair):board.paste(im.resize((816,459),Image.Resampling.LANCZOS),(32+880*col,y))
  text(board,(44,y+12),f'{"全分辨率" if div==1 else "1/"+str(div)}  / t=2s',24,c='#eff4fd',b=True)
 text(board,(32,1650),'1920×1080 → 1/8 为 240×135。对照不增加烟团数量；只是材质数据与帧插值不同。',20)
 board.save(OUT/'comparison-763-vs-exp1.png')
 hero=Image.new('RGB',(1760,610),bg);text(hero,(32,15),'1/8 离屏对比：相同烟团、烟龄、运动和机位',30,b=True);text(hero,(32,59),'763 静态缓存冷烟',21,c='#eab375');text(hero,(912,59),'实验：冷烟演化＋大块明暗',21,c='#74d8cc')
 for col,im in enumerate(pairs[-1]):hero.paste(im.resize((816,459),Image.Resampling.LANCZOS),(32+880*col,98))
 text(hero,(32,574),'真实共享 GLSL，1920×1080 → 240×135；中性光照，不含 Photon 全局光照／泛光。',21,c='#afbdd2');hero.save(OUT/'hero-1over8.png')
 # Freeze simulation at t=2s; move the camera independently, at the target low resolution.
 board=Image.new('RGB',(1760,1190),bg);text(board,(32,18),'冻结烟团，改变机位：1/8 离屏对比',32,b=True)
 for row,e in enumerate([65,88.5]):
  for col,exp in enumerate([False,True]):
   im=renderer.render(exp,2,e,8);im.save(OUT/f'{"exp1" if exp else "763"}-t2-elev{e}-div8.png');board.paste(im.resize((816,459),Image.Resampling.LANCZOS),(32+880*col,110+row*520))
   text(board,(44+880*col,120+row*520),f'{"实验" if exp else "763"} / 俯角 {e:g}°',23,b=True)
 text(board,(32,1145),'仍是相机朝向面片；本实验改善局部材质演化，不宣称恢复真实多视角体积。',20)
 board.save(OUT/'camera-763-vs-exp1.png')
 # Temporal progression; same material age drives the Java codec, not wall-clock randomness.
 board=Image.new('RGB',(1760,1710),bg);text(board,(32,18),'时间演化：1/8，逐行 0.5 / 1.5 / 3 秒',32,b=True)
 for row,age in enumerate([.5,1.5,3]):
  for col,exp in enumerate([False,True]):
   im=renderer.render(exp,age,25,8);im.save(OUT/f'{"exp1" if exp else "763"}-t{age}-side-div8.png');board.paste(im.resize((816,459),Image.Resampling.LANCZOS),(32+880*col,110+row*520))
   text(board,(44+880*col,120+row*520),f'{"实验" if exp else "763"} / t={age:g}s',23,b=True)
 board.save(OUT/'time-763-vs-exp1.png')
 renderer.close();report={'renderer':renderer.context.renderer,'viewport':[W,H],'baseline':'milestone/0.1.763','experiment':'0.1.764-cold-smoke.exp2','seed':524,'power':20,'source_shader_hashes':[hashlib.sha256(s.encode()).hexdigest() for s in renderer.sources],'records':renderer.records,'method':'Actual shared GLSL shaders, same world nodes, actual production depth-reduce and bilateral-upsample shaders in offscreen OpenGL. Not Minecraft/Photon screenshot or a performance benchmark.','omitted':['world GI/Photon tone map and bloom','fire, dust columns, sparks','full real-world particle sorting and moving hull scene'],'counts_unchanged':True}
 (OUT/'render-report.json').write_text(json.dumps(report,indent=2));print(OUT/'comparison-763-vs-exp1.png')
if __name__=='__main__':main()
