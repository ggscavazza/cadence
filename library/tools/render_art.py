#!/usr/bin/env python3
"""Render every art frame the library references: Everkinetic pairs and Setlist pictograms."""
import json, os, sys, numpy as np
from PIL import Image
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import rig
from poses import PAIRS

EK=os.environ.get('SETLIST_EK', '/tmp/setlist-sources/everkinetic/dist/png')
TINT=(233,237,240); SIZE=512

def ek_frame(num, phase, box, size=SIZE):
    a=255-np.array(Image.open(f'{EK}/{num}-{phase}.png').convert('L'))
    im=Image.fromarray(a)
    x0,y0,x1,y1=box
    crop=im.crop((x0,y0,x1,y1))
    w,h=crop.size; side=int(max(w,h)*1.12)
    canvas=Image.new('L',(side,side),0)
    canvas.paste(crop,((side-w)//2,(side-h)//2))
    small=canvas.resize((size,size),Image.LANCZOS)
    arr=np.array(small)
    rgba=np.dstack([np.full((size,size),TINT[0],np.uint8),np.full((size,size),TINT[1],np.uint8),
                    np.full((size,size),TINT[2],np.uint8),arr])
    return Image.fromarray(rgba,'RGBA')

def ek_pair(num):
    ts=[255-np.array(Image.open(f'{EK}/{num}-{p}.png').convert('L')) for p in ('relaxation','tension')]
    ys,xs=np.where(ts[0]>8); ys2,xs2=np.where(ts[1]>8)
    box=(min(xs.min(),xs2.min()), min(ys.min(),ys2.min()), max(xs.max(),xs2.max())+1, max(ys.max(),ys2.max())+1)
    return [ek_frame(num,'relaxation',box), ek_frame(num,'tension',box)]

def main(out):
    amap=json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'art-map.json')))
    artdir=os.path.join(out,'exercises'); os.makedirs(artdir,exist_ok=True)
    written=set(); n=0
    for fid,info in amap.items():
        try: pair=ek_pair(info['num'])
        except FileNotFoundError: print('skip',info['num']); continue
        for i,img in enumerate(pair):
            path=f"{artdir}/ek-{info['num']}-{i}.webp"
            img.save(path,'WEBP',lossless=True,quality=100,method=4); n+=1; written.add(path)
    for k,(poses,props) in PAIRS.items():
        for i,p in enumerate(poses):
            img=rig.render(p,props=props,size=SIZE,ss=4)
            path=f'{artdir}/pg-{k}-{i}.webp'
            img.save(path,'WEBP',lossless=True,quality=100,method=4); n+=1; written.add(path)
    # writes is not files: the 166 Everkinetic-mapped exercises share 148 drawings, so a run
    # writes the same ek-<num>-<i>.webp more than once. The file count is what is on disk.
    print(f'frames {len(written)} files, {n} writes')

if __name__=='__main__':
    main(sys.argv[1] if len(sys.argv)>1 else 'library')
