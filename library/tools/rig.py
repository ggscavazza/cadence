"""Pictogram rig: joint-angle figure -> silhouette -> thin outline, plus simple equipment props."""
import math, numpy as np
from PIL import Image, ImageDraw, ImageFilter

SS=4; SIZE=512
SEG=dict(torso=0.265, neck=0.055, head=0.068,
         uarm=0.158, farm=0.148, thigh=0.245, shin=0.235, foot=0.075)
RAD=dict(torso=0.066, uarm=0.028, farm=0.024, thigh=0.042, shin=0.032, foot=0.020)
SHW=0.088; HIPW=0.068; SHOULDER_OUT=0.100

def ang(d):
    r=math.radians(d); return (math.cos(r), math.sin(r))
def step(p,d,l):
    v=ang(d); return (p[0]+v[0]*l, p[1]+v[1]*l)

def skeleton(pose):
    """Return joints in normalized coords."""
    hip=pose['hip']; torso=pose['torso']; perp=torso+90
    global SHW, HIPW
    ws=pose.get('w',1.0); SHW=0.088*ws; HIPW=0.068*ws
    neck=step(hip,torso,SEG['torso'])
    head=step(neck,torso+pose.get('head',0),SEG['neck']+SEG['head']*0.9)
    hipL=step(hip,perp,-HIPW); hipR=step(hip,perp,HIPW)
    shL=step(neck,perp,-SHW);  shR=step(neck,perp,SHW)
    out=dict(hip=hip,neck=neck,head=head,hipL=hipL,hipR=hipR,shL=shL,shR=shR,torso=torso,perp=perp)
    hands=[]; feet=[]
    for i,(a_up,a_fore) in enumerate(pose['arms']):
        sh = step(neck, perp, SHOULDER_OUT) if i==0 else step(neck, perp, -SHOULDER_OUT)
        elbow=step(sh,a_up,SEG['uarm']); wrist=step(elbow,a_fore,SEG['farm'])
        hands.append(dict(sh=sh,elbow=elbow,wrist=wrist))
    for i,(a_t,a_s,a_f) in enumerate(pose['legs']):
        hp = hipR if i==0 else hipL
        knee=step(hp,a_t,SEG['thigh']); ankle=step(knee,a_s,SEG['shin']); toe=step(ankle,a_f,SEG['foot'])
        feet.append(dict(hip=hp,knee=knee,ankle=ankle,toe=toe))
    out['hands']=hands; out['feet']=feet
    return out

def body_mask(j, W, wscale=1.0):
    img=Image.new('L',(W,W),0); d=ImageDraw.Draw(img)
    def cap(p,q,r):
        px,py=p[0]*W,p[1]*W; qx,qy=q[0]*W,q[1]*W; rr=r*W
        d.line([(px,py),(qx,qy)],fill=255,width=int(rr*2))
        for cx,cy in ((px,py),(qx,qy)):
            d.ellipse([cx-rr,cy-rr,cx+rr,cy+rr],fill=255)
    hipL,hipR,shL,shR=j['hipL'],j['hipR'],j['shL'],j['shR']
    d.polygon([(hipL[0]*W,hipL[1]*W),(shL[0]*W,shL[1]*W),(shR[0]*W,shR[1]*W),(hipR[0]*W,hipR[1]*W)],fill=255)
    cap(hipL,hipR,RAD['torso']*0.5); cap(shL,shR,RAD['torso']*0.46)
    r=SEG['head']*W; cx,cy=j['head'][0]*W,j['head'][1]*W
    d.ellipse([cx-r,cy-r,cx+r,cy+r],fill=255)
    for h in j['hands']:
        cap(h['sh'],h['elbow'],RAD['uarm']); cap(h['elbow'],h['wrist'],RAD['farm'])
    for f in j['feet']:
        cap(f['hip'],f['knee'],RAD['thigh']); cap(f['knee'],f['ankle'],RAD['shin']); cap(f['ankle'],f['toe'],RAD['foot'])
    return img

def outline(mask,px):
    im=Image.fromarray(mask); inner=im.filter(ImageFilter.MinFilter(2*px+1))
    a=np.array(im,dtype=np.int16)-np.array(inner,dtype=np.int16)
    return np.clip(a,0,255).astype(np.uint8)

# ---------- props: draw on a separate mask layer, same thin-outline treatment ----------
def prop_floor(y=0.94,x0=0.06,x1=0.94,t=0.005):
    def f(d,W): d.line([(x0*W,y*W),(x1*W,y*W)],fill=255,width=int(t*W*2))
    return f
def prop_bench(x0,x1,y,t=0.016):
    def f(d,W):
        d.rounded_rectangle([x0*W,y*W,x1*W,(y+t)*W], radius=t*W*0.45, fill=255)
        d.line([(x0*W+0.02*W,(y+t)*W),(x0*W+0.02*W,0.95*W)],fill=255,width=int(0.007*W*2))
        d.line([(x1*W-0.02*W,(y+t)*W),(x1*W-0.02*W,0.95*W)],fill=255,width=int(0.007*W*2))
    return f
def prop_bar_through(p1,p2,plate=0.030,t=0.010):
    def f(d,W):
        d.line([(p1[0]*W,p1[1]*W),(p2[0]*W,p2[1]*W)],fill=255,width=int(t*W*2))
        for p in (p1,p2):
            r=plate*W; d.ellipse([p[0]*W-r,p[1]*W-r,p[0]*W+r,p[1]*W+r],fill=255)
    return f
def prop_dumbbells(j, r=0.022):
    def f(d,W):
        for h in j['hands']:
            for dx in (-0.018,0.018):
                cx=(h['wrist'][0]+dx)*W; cy=h['wrist'][1]*W; rr=r*W*0.62
                d.ellipse([cx-rr,cy-rr,cx+rr,cy+rr],fill=255)
                d.line([(cx-rr,cy-rr*1.9),(cx-rr,cy+rr*1.9)],fill=255,width=int(0.008*W))
                d.line([(cx+rr,cy-rr*1.9),(cx+rr,cy+rr*1.9)],fill=255,width=int(0.008*W))
    return f
def prop_bar_hands(j, dx=0.19, plate=0.028):
    """barbell held in both hands: horizontal bar through the mean wrist height"""
    def f(d,W):
        w=[h['wrist'] for h in j['hands']]
        y=sum(p[1] for p in w)/len(w); x=sum(p[0] for p in w)/len(w)
        d.line([((x-dx)*W,y*W),((x+dx)*W,y*W)],fill=255,width=int(0.010*W*2))
        for px in (x-dx,x+dx):
            r=plate*W; d.ellipse([px*W-r,y*W-r,px*W+r,y*W+r],fill=255)
    return f
def prop_bar_above(y,x0,x1,t=0.010,plate=0.026):
    def f(d,W):
        d.line([(x0*W,y*W),(x1*W,y*W)],fill=255,width=int(t*W*2))
        for px in (x0,x1):
            r=plate*W; d.ellipse([px*W-r,y*W-r,px*W+r,y*W+r],fill=255)
    return f
def prop_bars_parallel(y, x0, x1, t=0.009):
    def f(d,W):
        for x in (x0,x1):
            d.line([(x*W,(y)*W),(x*W,0.94*W)],fill=255,width=int(t*W*2))
    return f
def prop_rope(j, apex=(0.5,0.10)):
    def f(d,W):
        w=j['hands']; x0,y0=w[0]['wrist']; x1,y1=w[1]['wrist']
        d.line([(x0*W,y0*W),(apex[0]*W,apex[1]*W),(x1*W,y1*W)],fill=255,width=int(0.006*W*2),joint='curve')
    return f
def prop_wheels(y=0.86, r=0.085):
    def f(d,W):
        for x in (0.30,0.70):
            rr=r*W; cx,cy=x*W,y*W
            d.ellipse([cx-rr,cy-rr,cx+rr,cy+rr],outline=255,width=int(0.010*W))
    return f
def combine(*ps):
    def f(d,W):
        for p in ps:
            if p: p(d,W)
    return f

def render(pose, props=None, size=SIZE, tint=(233,237,240), line_frac=0.0032, ss=SS, pad=1.10):
    W=SIZE*ss
    j=skeleton(pose)
    body=body_mask(j,W,pose.get('w',1.0))
    extra=Image.new('L',(W,W),0); d=ImageDraw.Draw(extra)
    if callable(props): props(d,W)
    elif props:
        for p in props: p(d,W)
    mask=np.maximum(np.array(body), np.array(extra))
    edge=outline(mask, px=max(1,int(line_frac*W)))
    ys,xs=np.where(edge>16)
    if len(ys)==0: raise ValueError('empty frame')
    x0,x1,y0,y1=xs.min(),xs.max()+1,ys.min(),ys.max()+1
    crop=Image.fromarray(edge).crop((x0,y0,x1,y1))
    w,h=crop.size; side=int(max(w,h)*pad)
    canvas=Image.new('L',(side,side),0)
    canvas.paste(crop,((side-w)//2,(side-h)//2))
    small=canvas.resize((size,size),Image.LANCZOS)
    arr=np.array(small)
    rgba=np.dstack([np.full((size,size),tint[0],np.uint8),np.full((size,size),tint[1],np.uint8),
                    np.full((size,size),tint[2],np.uint8),arr])
    return Image.fromarray(rgba,'RGBA')
