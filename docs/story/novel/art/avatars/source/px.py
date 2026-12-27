"""Pixel portrait engine: shapes are sampled at 8x and thresholded onto a 120 grid, no antialiasing."""
import numpy as np
from PIL import Image, ImageDraw
N=150;S=8;U=N*S/120
def hexc(h):h=h.lstrip('#');return tuple(int(h[i:i+2],16) for i in(0,2,4))
def smooth(P,closed=True,k=10):
    """Catmull-Rom through the points. A point given as (x,y,1) is a hard corner."""
    P=[tuple(p) for p in P];n=len(P);out=[]
    for i in range(n if closed else n-1):
        p1=P[i];p2=P[(i+1)%n];p0=P[i-1] if (closed or i) else p1;p3=P[(i+2)%n] if (closed or i+2<n) else p2
        if len(p1)>2:p0=p1
        if len(p2)>2:p3=p2
        for t in np.linspace(0,1,k,endpoint=False):
            f=lambda a:.5*((2*p1[a])+(-p0[a]+p2[a])*t+(2*p0[a]-5*p1[a]+4*p2[a]-p3[a])*t*t+(-p0[a]+3*p1[a]-3*p2[a]+p3[a])*t**3)
            out.append((f(0),f(1)))
    if not closed:out.append(P[-1][:2])
    return out
class M:
    """A transform: rotation about a point, flip and shift, so a head can be tilted as a whole."""
    def __init__(s,a=0,cx=60,cy=92,dx=0,dy=0,sx=1,sy=1):s.a=np.radians(a);s.c=(cx,cy);s.d=(dx,dy);s.s=(sx,sy)
    def __call__(s,P):
        o=[]
        for p in P:
            x=(p[0]-s.c[0])*s.s[0];y=(p[1]-s.c[1])*s.s[1];c,n=np.cos(s.a),np.sin(s.a)
            o.append((x*c-y*n+s.c[0]+s.d[0],x*n+y*c+s.c[1]+s.d[1]))
        return o
I=M()
Z=1.08;ZX,ZY=61,50
zx=lambda x:((x-ZX)*Z+60)*U
zy=lambda y:((y-ZY)*Z+55.5)*U
def poly(P,m=I):
    im=Image.new('L',(N*S,N*S));ImageDraw.Draw(im).polygon([(zx(x),zy(y)) for x,y in m(P)],fill=255)
    a=np.asarray(im,dtype=np.uint16).reshape(N,S,N,S).mean((1,3));return a>=127
def stroke(P,w,m=I,taper=True,k=10):
    """A line of the given width, thinner at both ends."""
    Q=np.array(m(smooth(P,False,k)));im=Image.new('L',(N*S,N*S));d=ImageDraw.Draw(im);L=len(Q)
    for i in range(L-1):
        for u in np.linspace(0,1,8,endpoint=False):
            t=(i+u)/(L-1);q=Q[i]*(1-u)+Q[i+1]*u;r=w/2*((np.sin(np.pi*min(1,t*.9+.05)))**.55 if taper else 1)*U*Z;r=max(r,.5*S)
            d.ellipse([zx(q[0])-r,zy(q[1])-r,zx(q[0])+r,zy(q[1])+r],fill=255)
    a=np.asarray(im,dtype=np.uint16).reshape(N,S,N,S).mean((1,3));return a>=112
def lockpoly(P,w,k=12,p=.75,start=1.0):
    """A tapered strand along the curve: full width at the root, a point at the tip."""
    C=np.array(smooth(P,False,k));T=np.gradient(C,axis=0);T/=np.linalg.norm(T,axis=1)[:,None]+1e-9
    n=np.stack([-T[:,1],T[:,0]],1);t=np.linspace(0,1,len(C));r=(w/2*np.clip((1-t),0,1)**p*(start+(1-start)*np.minimum(1,t*3)))[:,None]
    return [tuple(q) for q in C+n*r]+[tuple(q) for q in (C-n*r)[::-1]],[tuple(q) for q in C]
def grow(a):
    b=a.copy();b[1:]|=a[:-1];b[:-1]|=a[1:];b[:,1:]|=a[:,:-1];b[:,:-1]|=a[:,1:];return b
class Canvas:
    def __init__(s,bg):s.a=np.zeros((N,N,3),np.uint8);s.a[:]=hexc(bg)
    def put(s,mask,c,clip=None):
        if clip is not None:mask=mask&clip
        s.a[mask]=hexc(c)
    def ink(s,mask,c='#120d18'):s.a[grow(mask)&~mask]=hexc(c)
    def img(s,k=8):return Image.fromarray(s.a).resize((N*k,N*k),Image.NEAREST)
