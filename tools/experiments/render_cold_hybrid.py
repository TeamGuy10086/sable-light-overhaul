"""Matched hybrid/763 preview, source-local noise checks, and bounded GPU-stage timing."""
from pathlib import Path
import json,hashlib,math,statistics,subprocess
import numpy as np
from PIL import Image
from hybrid_renderer import Hybrid
from render_cold_comparison import ROOT,OUT,text,W,H
from render_cold_geometry import pair,save_gif
DEST=OUT/'hybrid';DEST.mkdir(exist_ok=True)
def main():
 r=Hybrid();timings=[];summaries=[]
 # Fixed context, warmed programs/targets, sequential ABBA. No game or shaderpack runtime.
 for copies in [1,4]:
  for h in [False,True]*4:r.render_hybrid(h,copies=copies,read=False)
  records=[]
  for h in [False,True,True,False]*4:
   r.render_hybrid(h,copies=copies,read=False);records.append(r.last.copy())
  for h in [False]*8:
   r.render_hybrid(h,copies=copies,divisor=1,read=False)
  for i in range(8):
   r.render_hybrid(False,copies=copies,divisor=1,read=False);records.append(r.last.copy())
  timings+=records
  for name,h,div in [('763_1over8',False,8),('hybrid_1over8',True,8),('763_full',False,1)]:
   q=[x for x in records if x['hybrid']==h and x['divisor']==div];vals=[x['gpu_sum_ms'] for x in q]
   summaries.append({'mode':name,'copies':copies,'puffs':q[0]['puffs'],'samples':len(q),'gpu_sum_ms_median':statistics.median(vals),'p10':float(np.quantile(vals,.1)),'p90':float(np.quantile(vals,.9)),'stage_medians':{k:statistics.median([x['gpu_stage_ms'][k] for x in q]) for k in q[0]['gpu_stage_ms']}})
  print('timings',summaries[-3:],flush=True)
 # Baseline equivalence and disabled detail really leave the low-body result unchanged.
 a=r.render_hybrid(False);z=r.render_hybrid(True,strength=0);d=np.abs(np.array(a,dtype=np.int16)-np.array(z,dtype=np.int16));assert d.max()<=1,(d.max(),d.mean())
 b=r.render_hybrid(True);again=r.render_hybrid(True);assert np.array_equal(np.array(b),np.array(again))
 empty=r.render_hybrid(False,age=5.25);emptyH=r.render_hybrid(True,age=5.25);assert np.array_equal(np.array(empty),np.array(emptyH))
 a.save(DEST/'763-1over8.png');b.save(DEST/'hybrid-1over8.png')
 hero=pair(a,b,'1/8主体＋全分辨率细节 / 相同26团、烟龄2s、机位','右：763主体＋全分辨率局部细节')
 hero.save(DEST/'comparison.png')
 crop=Image.new('RGB',(1640,650),'#111a29');text(crop,(20,10),'原尺寸局部对比（1:1像素，不放大锐化）',28,b=True)
 for x,img,label in [(20,a,'763 / 1/8'),(840,b,'1/8主体＋全分辨率细节')]:
  crop.paste(img.crop((560,330,1360,870)),(x,62));text(crop,(x,608),label,22)
 crop.save(DEST/'comparison-crop.png')
 # Freeze smoke; move camera around the steep-pitch case and return to the same pose.
 cam=[]
 for i in range(24):
  e=25+63.5*math.sin(i/23*math.pi);left=r.render_hybrid(False,elevation=e);right=r.render_hybrid(True,elevation=e)
  cam.append(pair(left,right,f'冻结烟龄2s／相机连续升降和俯角变化 {e:.1f}°','局部细节跟随烟团；仍为billboard'))
 assert np.array_equal(np.array(cam[0]),np.array(cam[-1])), 'camera return changed anchored detail'
 save_gif(cam,DEST/'camera-motion.gif',120)
 frames=[]
 for i,t in enumerate(np.linspace(0,5.25,48)):
  left=r.render_hybrid(False,age=float(t));right=r.render_hybrid(True,age=float(t));frames.append(pair(left,right,f'完整主冷烟演化／t={t:.2f}s／1/8主体','局部细节随烟团运动、旋转和消散'))
  if i%12==0:print('hybrid animation',i,flush=True)
 save_gif(frames,DEST/'geometry-evolution.gif',110)
 report={'experiment':'offline-hybrid-1','baseline':'milestone/0.1.763','renderer':r.context.renderer,'resolution':[W,H],'body_resolution':[W//8,H//8],'body':'763 shader and atlas, no exp1 dark-contrast atlas','detail':'one additional full-resolution card batch, cached RG8 tile, additive weighted signed detail, existing bilateral compose extended','extra_draws_per_batch':1,'extra_vertices_per_puff':6,'extra_target':'RG16F','extra_target_mib_1080p':W*H*4/2**20,'extra_target_mib_4k':3840*2160*4/2**20,'detail_tile_mib':256*256*2/2**20,'additional_compose_texture_reads_per_pixel':1,'detail_shader_texture_reads_per_surviving_fragment':3,'max_samplers_in_one_pass':5,'detail_stage_samplers':3,'zero_strength_max_rgb_byte_error':int(d.max()),'repeat_same_pose_pixel_identical':True,'camera_return_pixel_identical':True,'empty_frame_pixel_identical':True,'gpu_timings':summaries,'raw_timing_records':timings,'timing_scope':'GL_TIME_ELAPSED stage sums; warmups excluded; ABBA for 1/8 modes; same context/geometry. Excludes allocation, uploads, readback, scene construction and game/shaderpack. Not full frame/FPS or target hardware guarantee. Other desktop GPU activity not completely isolated.','limitations':['detail averages overlapping cards, not frontmost per-puff identity','no recovery of missing geometric holes or true volume/parallax','no Photon GI/bloom/MRT integration, hull or wind','not wired into runtime; no deployable new mod or pack'],'not_merged':True,'not_deployed':True}
 report['sources']={str(p.relative_to(ROOT)):hashlib.sha256(p.read_bytes()).hexdigest() for p in [ROOT/'tools/experiments/hybrid_renderer.py',ROOT/'tools/experiments/shaders/cold_detail.frag',ROOT/'tools/experiments/assets/cold_detail_noise.png']}
 (DEST/'report.json').write_text(json.dumps(report,indent=2));r.close();print(DEST/'comparison.png')
if __name__=='__main__':main()
