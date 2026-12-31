# Рисунок собран из сада приложения. Порядок: stills.py, clip.py, logo.py
import os
HERE=os.path.dirname(os.path.abspath(__file__))+"/"
import numpy as np,sys,os,colorsys
from PIL import Image
rng=np.random.default_rng(7)
G=Image.open(HERE+'school-garden.png').convert('RGB').resize((512,768),Image.BOX)
g=np.asarray(G).astype(float)/255
def hsv(a):
    mx=a.max(-1);mn=a.min(-1);d=mx-mn+1e-9
    r,gg,b=a[...,0],a[...,1],a[...,2]
    h=np.where(mx==r,((gg-b)/d)%6,np.where(mx==gg,(b-r)/d+2,(r-gg)/d+4))*60
    return h,d/(mx+1e-9),mx
def rgb(h,s,v):
    i=(h/60)%6;f=i-np.floor(i);p=v*(1-s);q=v*(1-f*s);t=v*(1-(1-f)*s);k=np.floor(i).astype(int)
    R=np.choose(k,[v,q,p,p,t,v]);Gc=np.choose(k,[t,v,v,q,p,p]);B=np.choose(k,[p,p,t,v,v,q]);return np.stack([R,Gc,B],-1)
def dil(m,n=1):
    for _ in range(n):
        o=m.copy();o[1:]|=m[:-1];o[:-1]|=m[1:];o[:,1:]|=m[:,:-1];o[:,:-1]|=m[:,1:];m=o
    return m
def noise(shape,cell,seed):
    r=np.random.default_rng(seed);h,w=shape;gx=r.random((h//cell+3,w//cell+3));y,x=np.mgrid[0:h,0:w]/cell
    i,j=y.astype(int),x.astype(int);fy,fx=y-i,x-j;fy=fy*fy*(3-2*fy);fx=fx*fx*(3-2*fx)
    return (gx[i,j]*(1-fx)+gx[i,j+1]*fx)*(1-fy)+(gx[i+1,j]*(1-fx)+gx[i+1,j+1]*fx)*fy
# осенний сад: зелень становится красной и рыжей, как меняет листву само приложение
h,s,v=hsv(g);green=(h>48)&(h<172)&(s>.22);H2=np.where(green,(h-48)/124*-26+30,h)%360
n=noise(h.shape,46,3);H2=np.where(green,(H2-10*n+4)%360,H2)
aut=rgb(H2,np.where(green,np.clip(s*1.05,0,1),s),np.where(green,v*.96,v))
# красная крона как отдельный спрайт
yy,xx=np.mgrid[0:768,0:512];lim=np.interp(yy[:,0],[0,26,60,125,160,250,300],[352,340,362,368,414,416,440])[:,None]
red=((h>340)|(h<13))&(s>.45)&(v>.25)&(xx>lim)&(yy<305)
from collections import deque
clump=dil(red,2);clump=~dil(~clump,1)
cr=np.dstack([aut,clump.astype(float)])[0:305,335:512]
cr[...,:3]=np.where((hsv(cr[...,:3])[2]<.24)[...,None]|((hsv(cr[...,:3])[0]>25)&(hsv(cr[...,:3])[0]<330))[...,None],np.array([.13,.05,.11]),cr[...,:3])
def wood_pal(): return np.array([[112,52,28],[158,82,34],[201,118,46],[231,155,66],[250,190,98]])/255
WAT=np.array([[9,33,54],[12,52,74],[17,78,96],[36,118,130]])/255
INK=np.array([.055,.045,.10])
fat=.95
def maple(px,py,fat=.95):
    r=np.hypot(px,py);a=np.arctan2(px,py);k=a/(2*np.pi)*8;i=np.round(k);f=np.abs(k-i)*2;ai=np.abs(i)
    ln=np.where(ai<.5,1.,np.where(ai<1.5,.95,np.where(ai<2.5,.78,.5)));m=.33+(ln-.33)*np.power(1-f,fat)-r
    st=np.where((py<0)&(py>-1.3),.07-np.abs(px),-.2);return np.where(ai>3.5,st,m)
TOUCH=1.7
def ease(u): u=np.clip(u,0,1);return u*u*(3-2*u)
def leaf(t):
    fall=1-min(t/TOUCH,1);dr=ease((t-TOUCH-.2)/2.7);c=np.array([3.2*np.sin(fall*4)*fall-5.9*dr,.36+7.5*fall**1.15-.12*dr,-fall+8.3*dr])
    a=.7+fall*2.4+dr*1.3;b=fall*1.1*np.cos(fall*5)+.05;q=fall*.9*np.sin(fall*6)
    ca,sa,cb,sb,cg,sg=np.cos(a),np.sin(a),np.cos(b),np.sin(b),np.cos(q),np.sin(q)
    ry=np.array([[ca,0,sa],[0,1,0],[-sa,0,ca]]);rx=np.array([[1,0,0],[0,cb,-sb],[0,sb,cb]]);rz=np.array([[cg,-sg,0],[sg,cg,0],[0,0,1]]);return c,ry@rx@rz
HX,HZ=10.4,11.1
class Scene:
    def __init__(S,W,H):
        S.W,S.H=W,H;S.wide=W>H
        ro,ta,zoom=(np.array([-3.,11.5,18.5]),np.array([-4.8,.6,-4.]),1.75) if S.wide else (np.array([-1.6,15.5,19.]),np.array([-1.75,1.5,-5.]),1.62)
        f=ta-ro;f/=np.linalg.norm(f);r=np.cross(f,[0,1,0]);r/=np.linalg.norm(r);u=np.cross(r,f);S.ro,S.f,S.r,S.u,S.zoom=ro,f,r,u,zoom
        S.sc=(H if S.wide else W/.95)
        y,x=np.mgrid[0:H,0:W];ux=(2*(x+.5)-W)/S.sc;uy=-(2*(y+.5)-H)/S.sc
        d=f*zoom+r*ux[...,None]+u*uy[...,None];S.rd=d/np.linalg.norm(d,axis=-1,keepdims=True)
        S.bg()
    def plane(S,h):
        t=(h-S.ro[1])/S.rd[...,1];t=np.where(t>0,t,1e6);return S.ro[0]+S.rd[...,0]*t,S.ro[2]+S.rd[...,2]*t,t
    def proj(S,p):
        q=np.array(p)-S.ro;z=q@S.f;return (S.zoom*(q@S.r)/z*S.sc+S.W)/2,(S.H-S.zoom*(q@S.u)/z*S.sc)/2
    def bg(S):
        W,H=S.W,S.H;im=np.zeros((H,W,3));px,pz,t=S.plane(-4.2);back=-24 if not S.wide else -19
        S.ver=(pz>back)&(t<1e5);top=np.argmax(S.ver.any(1));S.top=top;S.ver[top:]=True;S.ver[:top]=False
        # сад
        if S.wide: x0,y0=0,max(0,470-top)
        else: x0,y0=236,max(0,430-top)
        crop=aut[y0:y0+top+4,x0:x0+W] if W<=512-x0 else None
        if crop is None:
            m=np.concatenate([aut,aut[:,::-1]],1);crop=m[y0:y0+top+4,x0:x0+W]
        S.gx,S.gy=x0,y0;im[:crop.shape[0]]=crop;S.garden=im[:top].copy()
        hh,ss,vv=hsv(S.garden);S.gw=(hh>172)&(hh<205)&(ss>.45)
        # веранда
        P=wood_pal();k=np.floor(px/3.4).astype(int);gr=noise((H,W),5,5);fib=np.floor(px*5.5).astype(int);seg=np.floor(pz/6+((fib*7919)%97)/97.).astype(int);q=((fib*2654435+seg*40503)%1009)/1009.
        lev=np.clip(1+(q>.8).astype(int)-(q<.2)*(q>.05),0,4);c=P[lev]*np.array([.62,.55,.72])
        edge=np.zeros((H,W),bool);edge[:,1:]|=k[:,1:]!=k[:,:-1];j=np.floor((pz+k%3*5)/15).astype(int);edge[1:]|=(j[1:]!=j[:-1])&(k[1:]==k[:-1]);c[edge]=INK*1.5+[.05,.01,0]
        sh=(np.maximum(np.abs(px-1.7)-HX,np.abs(pz-.9)-HZ)<1.2);c=np.where(sh[...,None],c*.5,c)
        im=np.where(S.ver[...,None],c,im)
        rows=slice(top,top+5);im[rows]=P[3]*[.8,.72,.75];im[top+4]=INK;im[top]=INK
        S.base=im
        # доска, грани
        bx,bz,bt=S.plane(0.);S.bx,S.bz=bx,bz;S.onb=(np.abs(bx)<HX)&(np.abs(bz)<HZ)&(bt<1e5)
        tz=(HZ-S.ro[2])/S.rd[...,2];fx=S.ro[0]+S.rd[...,0]*tz;fy=S.ro[1]+S.rd[...,1]*tz;S.front=(tz>0)&(np.abs(fx)<HX)&(fy<0)&(fy>-4.2)&~S.onb
        tx=(-HX-S.ro[0])/S.rd[...,0];sy=S.ro[1]+S.rd[...,1]*tx;sz=S.ro[2]+S.rd[...,2]*tx;S.side=(tx>0)&(np.abs(sz)<HZ)&(sy<0)&(sy>-4.2)&~S.onb&~S.front
        g1=np.sin(fy*7+np.sin(fx*.6)*1.5);c1=P[np.clip(1+(g1>.4).astype(int)-(g1<-.75),0,4)]*[.8,.72,.72];c1=np.where((fy>-.45)[...,None],P[2],c1)
        b=S.base;b=np.where(S.front[...,None],c1,b);b=np.where(S.side[...,None],P[0]*.85,b);S.base=b
        allb=S.onb|S.front|S.side;S.out=dil(allb)&~allb
        S.base[S.out]=INK
        S.can=S.canopy()
        S.rf=np.zeros((305,W,4))
        for x in range(-70,W,105):
            for yy_,fl in((-60,0),(55,1)):
                c=cr[:,::-1] if fl else cr;x0=x+40*fl
                for Y in range(max(0,yy_),min(305,yy_+305)):
                    a,b=max(x0,0),min(x0+cr.shape[1],W)
                    if a<b:
                        q=c[Y-yy_,a-x0:b-x0];S.rf[Y,a:b]=np.where(q[...,3:]>.5,q,S.rf[Y,a:b])
    def canopy(S):
        W,H=S.W,S.H;L=[]
        def put(sx,sy,flip,dark,ph,rot=0):
            c=cr[:,::-1] if flip else cr
            if rot:c=np.rot90(c,rot)
            c=c.copy();c[...,:3]*=dark
            if S.wide and not rot:
                nn=noise(c.shape[:2],9,int(sx)%50+60);Y=np.arange(c.shape[0])[:,None];c[...,3]*=(Y+nn*46<178)
            L.append((c,sx,sy,ph))
        dk=lambda d:np.array([d,d*.93,min(1,d*1.15)])
        # срез спрайта всегда уходит за край кадра: слева зеркально, справа прямо, сверху повёрнут
        R=W-cr.shape[1]
        if S.wide:
            for x,y,fl,d,p in((-70,-120,1,.6,0),(-105,-165,1,1.,3),(R+62,-112,0,.6,1),(R+98,-165,0,1.,4)):put(x,y,fl,dk(d),p)
        else:
            put(-20,-120,0,dk(.6),4,1)
            for x,y,fl,d,p in((-100,-130,1,.6,3),(R+70,-150,0,.6,5),(-125,-190,1,1.,1.5)):put(x,y,fl,dk(d),p)
        return L
    def ringf(S,t,d):
        out=np.zeros_like(d)
        if t<=0:return out
        for k in range(7):
            r=(t-k*.42)*5.4
            if r<=0:continue
            a=np.exp(-r*.045-max(0,t-1.5)*.62)*(1. if k<5 else .8)
            out=np.where(np.abs(d-r)<.17+.008*r,np.maximum(out,a),out);out=np.where(np.abs(d-r-.42)<.2,np.minimum(out,-a*.8)*(out<=0)+out*(out>0),out)
        return out
    def frame(S,T):
        W,H=S.W,S.H;im=S.base.copy();t=T-TOUCH;tick=int(T*8)
        # вода сада: блики ходят строками
        top=S.top;gd=S.garden;yy,xx=np.mgrid[0:top,0:W];sh=np.round(1.6*np.sin(yy*.9+tick*.8)).astype(int);xs=np.clip(xx+sh,0,W-1);mv=gd[yy,xs];ok=S.gw&S.gw[yy,xs];im[:top]=np.where(ok[...,None],mv,gd)
        im[:top]*=np.array([.80,.70,.86]);
        im[top:]=np.where((S.out[top:])[...,None],INK,im[top:])
        # верх доски
        d=np.hypot(S.bx,S.bz*1.);wet=(t>0)&(d<t*5.4+.35);rg=S.ringf(t,d)
        dr=np.where(d>1e-3,1/np.maximum(d,1e-3),0);amp=np.sign(rg)*np.abs(rg)*.38;qx=S.bx+S.bx*dr*amp;qz=S.bz+S.bz*dr*amp
        P=wood_pal();fb=np.floor(qx*4.+.35*np.sin(qz*.5)).astype(int);sg=np.floor(qz/5+((fb*7919)%97)/97.).astype(int);gr=((fb*2654435+sg*40503)%1009)/1009.;lev=3+(gr>.72).astype(int)-(gr<.14)
        sd=noise((64,64),9,12);dx=np.clip(((S.bx+12)*2.2).astype(int),0,63);dz=np.clip(((S.bz+12)*2.2).astype(int),0,63);dap=sd[dz,dx]<.5;lev=lev-dap
        c,M=leaf(T);Lt=np.array([-.55,.62,-.42]);Lt/=np.linalg.norm(Lt)
        def lf(ox,oy,oz,dx,dy,dz):
            o=np.stack([ox-c[0],oy-c[1],oz-c[2]],-1)@M;q=np.stack(np.broadcast_arrays(dx,dy,dz),-1)@M;tt=-o[...,1]/np.where(np.abs(q[...,1])<1e-6,1e-6,q[...,1]);p=o+q*tt[...,None];return p[...,0]/3.,-p[...,2]/3.,tt
        u,vv,tt=lf(S.bx,np.zeros((H,W)),S.bz,*Lt);shd=(maple(u,vv)>0)&(tt>0);lev=lev-shd*2
        col=P[np.clip(lev,0,4)]
        # вода доски
        r=np.random.default_rng(100+tick//2);row=np.arange(H);jit=np.round(1.3*np.sin(row*1.3+tick*.7)).astype(int);xi=np.clip(np.arange(W)[None]+jit[:,None],0,W-1)
        nz=S.n1[row[:,None],xi] if hasattr(S,'n1') else None
        if nz is None:
            S.n1=np.repeat(noise((H//2+1,W),7,21),2,0)[:H];S.n2=np.repeat(noise((H//2+1,W),13,22),2,0)[:H];nz=S.n1[row[:,None],xi]
        wl=np.where(nz>.72,2,np.where(nz>.42,1,0));wc=WAT[wl]
        # отражение кроны: блоки спрайта, перевёрнутые, в полосах
        sy=(S.refy0-row)[:,None]+np.round(amp*7).astype(int)+0*xi if hasattr(S,'refy0') else None
        if sy is None:
            ys=np.where(S.onb.any(1))[0];S.refy0=ys[0]+ (240 if not S.wide else 190);sy=(S.refy0-row)[:,None]+np.round(amp*7).astype(int)+0*xi
        rx=(xi+np.round(amp*9).astype(int));rc=S.rf[np.clip(sy,0,S.rf.shape[0]-1),np.clip(rx,0,W-1)];m=rc[...,3]>.5;m&=(nz<.62)
        wc=np.where(m[...,None],rc[...,:3]*[.52,.42,.62]+[.02,.04,.08],wc)
        col=np.where(wet[...,None],wc,col)
        # линии ровно в один пиксель
        ins=(np.abs(qx)<9.04)&(np.abs(qz)<9.04);ix=np.floor(qx+1e-6);iz=np.floor(qz+1e-6);ln=np.zeros((H,W),bool)
        ln[:,1:]|=(ix[:,1:]!=ix[:,:-1]);ln[1:]|=(iz[1:]!=iz[:-1]);g2=(np.abs(qx)<9.3)&(np.abs(qz)<9.3)&ln&ins
        ed=((np.abs(np.abs(qx)-9)<.1)&(np.abs(qz)<9.1))|((np.abs(np.abs(qz)-9)<.13)&(np.abs(qx)<9.1));g2|=ed
        for a in(-6,0,6):
            for b in(-6,0,6):g2|=(np.hypot(qx-a,(qz-b)*.8)<.24)
        col=np.where(g2[...,None],np.where(wet[...,None],col*.5+np.array([.10,.17,.22]),np.array([92,42,30])/255),col)
        # гребни кругов
        gap=(S.n1[:, ::-1]>.45);col=np.where(((rg>.28)&wet)[...,None],np.array([120,214,222])/255,col);col=np.where(((rg>.42)&wet&gap)[...,None],np.array([226,250,246])/255,col);col=np.where(((rg<-.25)&wet)[...,None],col*.55,col)
        im=np.where(S.onb[...,None],col,im)
        # камень
        gk=ease((t-.45)/.65)
        if gk>0:
            sx,sy0=S.proj((0,.1,0));ex,_=S.proj((.85,.1,0));R=max(1.,(ex-sx)*gk);y,x=np.mgrid[0:H,0:W];cy=sy0-1;e=((x+.5-sx)/R)**2+((y+.5-cy)/(R*.74))**2;m=e<1;o=dil(m)&~m
            im[dil(o|m)&~m&~o]=np.array([150,214,220])/255;im[o]=INK;im[m]=np.array([30,34,48])/255;im[m&(((x+.5-sx+R*.25)/R)**2+((y+.5-cy+R*.2)/(R*.74))**2<.32)]=np.array([62,72,94])/255
            hx,hy=int(sx-R*.38),int(cy-R*.36);im[hy,hx:hx+2]=[.93,.96,1.]
        # лист
        o=np.broadcast_to(S.ro,(H,W,3));u,vv,tt=lf(o[...,0],o[...,1],o[...,2],S.rd[...,0],S.rd[...,1],S.rd[...,2]);mm=maple(u,vv);m=(mm>0)&(tt>0);ot=dil(m)&~m;im[ot]=np.array([74,10,26])/255
        r_=np.hypot(u,vv);a=np.arctan2(u,vv)/(2*np.pi)*8;vein=(np.abs(a-np.round(a))*r_<.028)&(r_<.8);lc=np.where((r_<.42)[...,None],np.array([244,66,38])/255,np.array([214,34,34])/255);lc=np.where((r_>.72)[...,None],np.array([172,22,34])/255,lc);lc=np.where(vein[...,None],np.array([255,196,104])/255,lc);im=np.where(m[...,None],lc,im)
        # мелкие листья в воздухе
        for k in range(9):
            sp=.10+.05*(k%3);yy0=((k*.137+T*sp)%1.1)*H*.62-10;xx0=(k*.283*W+14*np.sin(T*1.4+k*2))%W;x,y=int(xx0),int(yy0)
            for q,(ax,ay) in enumerate(((0,0),(1,0),(0,1),(1,1),(2,1) if (tick+k)%2 else (-1,0))):
                if 0<=y+ay<S.H and 0<=x+ax<W:im[y+ay,x+ax]=np.array([[214,52,34],[240,112,40],[166,26,36]][(k+q)%3])/255
        # крона
        for c_,sx,sy_,ph in S.can:
            ox=sx+int(round(1.4*np.sin(T*1.7+ph)));oy=sy_+int(round(.8*np.sin(T*1.2+ph*2)));h_,w_=c_.shape[:2];x0,x1,y0,y1=max(ox,0),min(ox+w_,W),max(oy,0),min(oy+h_,H)
            if x0>=x1 or y0>=y1:continue
            s_=c_[y0-oy:y1-oy,x0-ox:x1-ox];im[y0:y1,x0:x1]=np.where(s_[...,3:]>.5,s_[...,:3],im[y0:y1,x0:x1])
        return im
PAL=None
def finish(im):
    """общая палитра на 64 цвета, без сглаживания"""
    global PAL
    a=Image.fromarray((np.clip(im,0,1)*255).astype(np.uint8))
    return a if PAL is None else a.quantize(palette=PAL,dither=0).convert('RGB')
def setpal(ims,n=160):
    global PAL
    w=np.concatenate([(np.clip(i,0,1)*255).astype(np.uint8) for i in ims],1);PAL=Image.fromarray(w).quantize(n,method=0,dither=0)
