"""Bake our own coherent 3D density into four 16-frame cold smoke impostor sequences.
The runtime stays one billboard/two frame fetches; this is not runtime volumetric reconstruction.
"""
from pathlib import Path
import json,hashlib,sys
import numpy as np
from PIL import Image
from OpenGL.GL import *
from offscreen_gl import Context
ROOT=Path(__file__).resolve().parents[2]
ASSET=ROOT/'src/main/resources/assets/sablelightoverhaul/textures/effect'
SIZE=128;GUTTER=2;TILE=132;VARIANTS=4;FRAMES=16

def centres(variant,phase):
 rng=np.random.default_rng(8071+variant*991)
 c=np.zeros((12,4),np.float32);c[0]=[-.03,-.05,0,.46]
 for i in range(1,12):
  a=2*np.pi*(i-1)/11+.27*variant;r=.27+.18*rng.random()
  c[i,:3]=[r*np.cos(a),r*np.sin(a),rng.uniform(-.21,.25)]
  c[i,3]=rng.uniform(.24,.38)
 for i in range(12):
  a=phase*(.9+.3*(i%3))*(1 if i%2 else -1)
  y,z=c[i,1:3].copy();c[i,1]=y*np.cos(a)-z*np.sin(a)+.035*np.sin(phase*2.4+i)
  c[i,2]=y*np.sin(a)+z*np.cos(a)
  c[i,0]+=.035*np.sin(phase*2+i*1.77)
 return c

def match_coverage(tile,target):
 a=tile[:,:,3];lo,hi=.1,6.
 for _ in range(24):
  k=(lo+hi)/2;v=1-np.power(np.maximum(1-a,1e-6),k)
  if v.mean()<target:lo=k
  else:hi=k
 new=1-np.power(np.maximum(1-a,1e-6),(lo+hi)/2)
 tile[:,:,:3]*=(new/np.maximum(a,1e-6))[:,:,None];tile[:,:,3]=new
 return tile

def bake():
 legacy=np.array(Image.open(ASSET/'tank_smoke.png').convert('RGBA'),np.float32)/255
 target=[]
 for v in range(4):
  vals=[]
  for i in range(v,64,4):
   d=legacy[i//8*TILE+2:i//8*TILE+130,i%8*TILE+2:i%8*TILE+130,:3]
   vals.append((1-np.prod(1-d,axis=2)).mean())
  target.append(float(np.mean(vals)))
 context=Context();context.surface(SIZE,SIZE)
 prog=context.program((Path(__file__).parent/'shaders/cold_volume_bake.frag').read_text())
 pixels=np.zeros((TILE*16,TILE*8,4),np.uint8);pixels[:1056]=np.uint8(np.round(legacy*255))
 stats=[]
 for variant in range(VARIANTS):
  for frame in range(FRAMES):
   phase=frame/(FRAMES-1);glUseProgram(prog);glUniform4fv(glGetUniformLocation(prog,'lobes'),12,centres(variant,phase));glUniform1f(glGetUniformLocation(prog,'phase'),phase);glUniform1f(glGetUniformLocation(prog,'seed'),variant*13.7)
   tile=context.draw(prog);tile=match_coverage(tile,target[variant])
   assert np.isfinite(tile).all();assert tile[:,:,3].max()>.30
   shade=tile[:,:,0]/np.maximum(tile[:,:,3],1e-6)
   # R is premultiplied shade/2 to retain highlights above one in RGBA8; other channels are moments.
   tile[:,:,0]*=.5
   data=np.uint8(np.clip(tile,0,1)*255+.5);padded=np.pad(data,((2,2),(2,2),(0,0)),mode='edge')
   k=64+variant*FRAMES+frame;x=k%8*TILE;y=k//8*TILE;pixels[y:y+TILE,x:x+TILE]=padded
   stats.append({'variant':variant,'frame':frame,'max_coverage':float(tile[:,:,3].max()),'mean_coverage':float(tile[:,:,3].mean()),'mean_shade':float(shade[tile[:,:,3]>.1].mean())})
  print('baked variant',variant,flush=True)
 context.close();out=ASSET/'cold_smoke_evolution.png';Image.fromarray(pixels).save(out)
 report={'variants':VARIANTS,'frames':FRAMES,'cell':SIZE,'gutter':GUTTER,'atlas':[1056,2112],'rgba_base_mib':pixels.nbytes/1048576,'legacy_prefix_bytes_identical':bool(np.array_equal(pixels[:1056],np.uint8(np.round(legacy*255)))),'targets':target,'stats':stats,'sha256':hashlib.sha256(out.read_bytes()).hexdigest()}
 report_path=ROOT/'build/cold-smoke-experiment/bake-report.json';report_path.parent.mkdir(parents=True,exist_ok=True);report_path.write_text(json.dumps(report,indent=2))
 print(out,report['sha256'])
if __name__=='__main__':bake()
