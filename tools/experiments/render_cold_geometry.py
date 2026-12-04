"""Full main-cold geometry/lifetime preview and real fragment-survival checks.
No gameplay, Photon GI, wind or hull simulation. Not a GPU timing benchmark.
"""
import json,math,hashlib
import numpy as np
from PIL import Image
from render_cold_comparison import Renderer,OUT,text,nodes

def pair(left,right,title,footer,left_label="763：相同运动与透明度"):
 im=Image.new('RGB',(1340,470),'#111a29');text(im,(18,9),title,24,b=True)
 for x,p in [(18,left),(682,right)]:im.paste(p.resize((640,360),Image.Resampling.LANCZOS),(x,55))
 text(im,(18,422),left_label,19,c='#eab375');text(im,(682,422),footer,19,c='#74d8cc');return im

def save_gif(frames,path,ms):
 # One shared palette prevents apparent temporal flicker from per-frame palette changes.
 sheet=Image.new('RGB',(670,235*8))
 for j,i in enumerate(np.linspace(0,len(frames)-1,8).astype(int)):sheet.paste(frames[i].resize((670,235)),(0,235*j))
 palette=sheet.quantize(colors=240)
 f=[x.quantize(palette=palette,dither=Image.Dither.NONE) for x in frames]
 f[0].save(path,save_all=True,append_images=f[1:],duration=ms,loop=0,optimize=False)

def main():
 r=Renderer();frames=[];checkpoints=[]
 for i,t in enumerate(np.linspace(0,5.25,64)):
  a=r.render(False,float(t),25,8);b=r.render(True,float(t),25,8)
  frame=pair(a,b,f'完整冷烟演化 / 1/8 / t={t:.2f}s / 存活 {len(nodes(t))} 团','实验：几何＋材质演化＋透明度早退')
  frames.append(frame)
  if i in [2,12,36,50]:checkpoints.append(frame)
  if i%12==0:print('geometry frame',i,flush=True)
 save_gif(frames,OUT/'geometry-evolution-vs-763.gif',83)
 board=Image.new('RGB',(1340,470*4),'#111a29')
 for i,f in enumerate(checkpoints):board.paste(f,(0,470*i))
 board.save(OUT/'geometry-evolution-vs-763.png');frames[24].save(OUT/'geometry-hero-1over8.png')
 camera_frames=[]
 for i in range(32):
  t=i/31;angle=25+63.5*math.sin(t*math.pi)
  a=r.render(False,2,angle,8);b=r.render(True,2,angle,8)
  camera_frames.append(pair(a,b,f'冻结烟龄2s，连续升降／调整俯角 {angle:.1f}° / 1/8','实验：相机朝向面片，非真体积'))
 save_gif(camera_frames,OUT/'camera-motion-vs-763.gif',100)
 # Validate actual discard, not just shader source ordering. Query counts passed samples,
 # including overlapping puffs; it is NOT GPU instructions/time saved.
 off=r.render(True,2,25,8,edge_cull=False);uncut=r.records[-1]
 on=r.render(True,2,25,8,edge_cull=True);cut=r.records[-1]
 zero=r.render(True,2,25,8,edge_cull=True,opacity_scale=0.);z=r.records[-1]
 assert z['surviving_fragment_samples']==0,z
 assert cut['surviving_fragment_samples']<uncut['surviving_fragment_samples'],(cut,uncut)
 no_particles=r.render(True,5.25,25,8);empty=r.records[-1]
 assert empty['puffs']==0 and np.array_equal(np.array(no_particles),np.array(zero))
 delta=np.abs(np.array(on,dtype=np.int16)-np.array(off,dtype=np.int16))
 pair(off,on,'透明软边剔除开关对照 / 同一实验材质 / t=2s / 1/8','实验：透明软边剔除开','实验：透明软边剔除关').save(OUT/'alpha-early-out-comparison.png')
 report={'baseline':'milestone/0.1.763','experiment':'0.1.764-cold-smoke.exp2','source_shader_sha256':[hashlib.sha256(s.encode()).hexdigest() for s in r.sources],'soft_edge_threshold':.016,'final_preview_min_alpha':.002,'seed':524,'power':20,'resolution':[1920,1080],'smoke_target':[240,135],'geometry_frames':64,'geometry_seconds':[0,5.25],'camera_frames':32,'geometry':'source-derived main cold spawn/radial deceleration/rise/expansion/signed slowing roll/lifetime opacity/retirement; deterministic shared nodes, not a Minecraft simulation','fragment_samples':{'cull_off':uncut['surviving_fragment_samples'],'cull_on':cut['surviving_fragment_samples'],'zero_opacity':z['surviving_fragment_samples']},'edge_cull_image_mean_rgb_byte_difference':float(delta.mean()),'end_has_no_particles':True,'new_samplers':0,'no_performance_claim':True,'omitted':['wind','hot fireball and emitted stems','dust columns','Photon lighting/bloom','hull collision'],'records':r.records}
 (OUT/'geometry-report.json').write_text(json.dumps(report,indent=2));r.close();print(json.dumps({k:v for k,v in report.items() if k!='records'},indent=2))
if __name__=='__main__':main()
