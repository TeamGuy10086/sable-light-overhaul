"""Targeted offscreen regression and material-only temporal preview."""
from pathlib import Path
import json
import numpy as np
from PIL import Image
from render_cold_comparison import Renderer,OUT,text

def main():
 r=Renderer();baseline=r.render(False,2,25,8);compat=r.render(False,2,25,8,new_shader_legacy=True)
 delta=np.abs(np.array(baseline,dtype=np.int16)-np.array(compat,dtype=np.int16));assert delta.max()<=1,(delta.max(),delta.mean())
 frames=[];palette=None
 for i,t in enumerate(np.linspace(0,5,40)):
  new=r.render(True,float(t),25,8,frozen_geometry_age=2)
  canvas=Image.new('RGB',(1340,465),'#111a29')
  text(canvas,(18,10),f'冻结节点/位置/尺寸，只推进材质时钟：{t:.2f}s  / 1/8',24,b=True)
  canvas.paste(baseline.resize((640,360),Image.Resampling.LANCZOS),(18,58));canvas.paste(new.resize((640,360),Image.Resampling.LANCZOS),(682,58))
  text(canvas,(18,425),'763 静态材质',20,c='#eab375');text(canvas,(682,425),'实验：内部翻卷与明暗共同演化',20,c='#74d8cc')
  if palette is None:palette=canvas.quantize(colors=192)
  frames.append(canvas.quantize(palette=palette,dither=Image.Dither.NONE))
  if i%10==0:print('temporal preview',i,flush=True)
 frames[0].save(OUT/'material-evolution-vs-763.gif',save_all=True,append_images=frames[1:],duration=125,loop=0,optimize=False)
 report={'legacy_new_shader_max_rgb_byte_error':int(delta.max()),'legacy_new_shader_mean_rgb_byte_error':float(delta.mean()),'fixed_geometry_age_seconds':2,'material_seconds':[0,5],'preview_frames':len(frames),'new_samplers':0,'full_resolution_offscreen_frames':len(r.records),'no_fps_claim':True}
 (OUT/'validation-report.json').write_text(json.dumps(report,indent=2));r.close();print(report)
if __name__=='__main__':main()
