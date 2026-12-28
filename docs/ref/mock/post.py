import sys,numpy as np
from PIL import Image
a=np.asarray(Image.open(sys.argv[1])).astype(float); al=a[...,3:]/255; rgb=a[...,:3]; H=len(a)
w=np.clip((rgb.max(-1,keepdims=True)-14)/40,0,1); w=np.maximum(w,(al>.985))
rgb=rgb*w+np.array([74,34,20.])*(1-w); al=al*(w+(1-w)*.40)
y=np.arange(H)[:,None,None]/H; al=np.where(w>.5,al,al*np.clip((1-y)/.18,0,1))
Image.fromarray(np.dstack([rgb,al*255]).clip(0,255).astype('uint8')).save(sys.argv[2],quality=91)
