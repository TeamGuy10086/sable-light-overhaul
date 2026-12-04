"""Own tileable, band-limited detail, cached once instead of per-fragment FBM."""
from pathlib import Path
import numpy as np
from PIL import Image
ROOT=Path(__file__).resolve().parents[2]
def main():
 n=256;rng=np.random.default_rng(76303);f=np.fft.fftfreq(n)*n;x,y=np.meshgrid(f,f);radius=np.sqrt(x*x+y*y)
 channels=[]
 for lo,hi in [(3,13),(10,37)]:
  spectrum=np.fft.fft2(rng.normal(size=(n,n)));band=np.exp(-(radius/hi)**4)*(1-np.exp(-(radius/lo)**4));a=np.fft.ifft2(spectrum*band).real;a/=a.std();channels.append(np.clip(a*.155+.5,0,1))
 a=np.stack([channels[0],channels[1],np.zeros((n,n)),np.ones((n,n))],axis=2)
 p=ROOT/'tools/experiments/assets/cold_detail_noise.png';p.parent.mkdir(exist_ok=True);Image.fromarray(np.uint8(a*255+.5),'RGBA').save(p);print(p)
if __name__=='__main__':main()
