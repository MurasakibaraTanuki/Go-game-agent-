from px import *
SKIN={'light':('#fdcf9f','#eaa071','#b8624a'),'tan':('#f2b581','#d28a58','#9a5136'),'deep':('#b97a50','#935a38','#5f3322')}
INK='#120d18'
# Head in its own coordinates: a slight three-quarter turn to the right.
FACE=[(37,46),(37.6,60),(39.6,72),(43.5,81),(52,91),(58,95.4),(65,95.2),(71.5,91),(79.5,81),(82.6,71),(84,60),(84,46),(74,26),(48,26)]
EAR_R=[(82.5,58),(86.5,54.5),(90,57),(90,64),(87,71),(82.5,74),(81,70)]
EAR_L=[(39,60),(35.8,56.5),(33.4,59),(34.2,66),(36.8,72),(40.5,74.5),(41.5,70)]
def body(c,p,m):
    sk,sh,dk=SKIN[p['skin']]
    neck=poly(smooth([(45.5,76,1),(45.5,94),(43,103),(33,117,1),(90,117,1),(80,103),(78,94),(78.5,74,1)]))
    c.ink(neck);c.put(neck,sk)
    c.put(poly(smooth([(44,84,1),(52,94),(61,99),(70,96),(79,84,1),(79,93),(73,101),(65,109,1),(56,104),(45,94,1)])),sh,neck)
    c.put(stroke([(71,97),(69,104),(66,110)],1),sh,neck);c.put(stroke([(50,99),(54,106),(57,110)],1),sh,neck)
    p['clothes'](c,p)
def head(c,p,m):
    sk,sh,dk=SKIN[p['skin']]
    for E in (EAR_L,EAR_R):
        e=poly(smooth(E),m);c.ink(e);c.put(e,sk)
    c.put(poly(smooth([(84.5,60),(87.5,58.5),(88,64),(85.5,69),(84,67),(86,63)]),m),sh)
    c.put(poly(smooth([(38,62),(36,61),(36.4,66),(39,70),(39.4,66)]),m),sh)
    f=poly(smooth(FACE),m);c.ink(f);c.put(f,sk);p['_face']=f
    # shade: side of the face, under the fringe
    c.put(poly(smooth([(37,48,1),(41,53),(40.6,63),(42.6,75),(47.5,84),(58,95.5,1),(46,88),(38,72),(36,58)]),m),sh,f)
def eye(c,p,m,x,y,w,side):
    """One eye with its centre at x,y. side -1 is the far one."""
    ir,ird=p['iris'];h=p.get('eyeh',5.3);s=side;f=p['_face']
    if p.get('closed'):
        c.put(stroke([(x-w/2,y+1),(x,y-2.2),(x+w/2,y+1)],2),INK);return
    L=x-w/2;R=x+w/2;tl=p.get('tilt',0)
    white=poly(smooth([(L+.8,y+.2),(x-w*.18,y-h*.5),(x+w*.25,y-h*.5+tl*.2),(R-.6,y-.8),(R-1.8,y+h*.34),(x,y+h*.45),(L+2.2,y+h*.32)]),m)
    c.put(white,'#f6efe6');c.put(stroke([(L+1,y-1),(x,y-h*.42),(R-1,y-1.6)],2.2,m),'#cdbfc4',white)
    ix=x+p.get('look',.4)
    iris=poly([(ix+w*.245*np.cos(a),y-.4+h*.56*np.sin(a)) for a in np.linspace(0,6.28,30)],m)&grow(white)
    c.put(iris,ir);c.put(iris&poly([(0,0),(120,0),(120,y-.6),(0,y-.6)],M(m_angle(m),*m.c)),ird)
    c.put(poly([(ix+w*.1*np.cos(a),y-.2+h*.27*np.sin(a)) for a in np.linspace(0,6.28,20)],m),INK)
    c.put(poly([(ix-2.3,y-2.5),(ix-.5,y-2.5),(ix-.5,y-.7),(ix-2.3,y-.7)],m),'#ffffff')
    # lash line, thicker to the outside
    o=1 if side>0 else -1
    P=[(L-.3,y-.2),(x-w*.22,y-h*.58),(x+w*.24,y-h*.62),(R+.4,y-1.4)]
    c.put(stroke(P,2.1,m),INK)
    if side>0:c.put(stroke([(R-2,y-2.6),(R+1.4,y-2.9)],1.6,m),INK)
    else:c.put(stroke([(L+2,y-1.4),(L-1.4,y-1.3)],1.6,m),INK)
    c.put(stroke([(x-w*.18,y+h*.52),(x+w*.26,y+h*.48)],.8,m),SKIN[p['skin']][2])
    c.put(stroke([(x-w*.32,y-h*.86),(x+w*.1,y-h*.98),(x+w*.42,y-h*.72)],.8,m),SKIN[p['skin']][1])
def m_angle(m):return np.degrees(m.a)
def features(c,p,m):
    sk,sh,dk=SKIN[p['skin']];y=p.get('eyey',61)
    eye(c,p,m,49.5,y,12,-1);eye(c,p,m,72.5,y,13,1)
    b=p.get('brow',0);bc=p['browc'];bw=p.get('browh',0)
    c.put(stroke([(42.6,y-7.9-b*.6-bw),(48.6,y-9.8-bw),(56,y-7.6+b-bw)],2.5,m),bc)
    c.put(stroke([(66,y-7.6+b-bw),(73,y-10.2-bw),(80.4,y-7.9-b*.6-bw)],2.7,m),bc)
    # nose
    c.put(poly(smooth([(57.8,y+1.5,1),(59.2,y+9),(57,y+13.6),(60.4,y+16,1),(61.2,y+12.6)]),m),sh)
    c.put(stroke([(58.4,y+14.6),(61,y+16.4)],1.1,m),dk);c.put(stroke([(64.8,y+15),(66,y+15)],.9,m),sh)
    my=y+23.6;mo=p.get('mouth','smile')
    if mo=='smile':
        c.put(stroke([(53.5,my-1),(58,my+1),(63,my+1.2),(69.5,my-1.8)],1.2,m),dk);c.put(stroke([(68.6,my-1.5),(69.8,my-2.3)],1,m),dk)
    if mo=='grin':
        t=poly(smooth([(52.6,my-1.6,1),(60,my-.2),(71,my-3.4,1),(68.4,my+2.4),(61.5,my+4.6),(55.4,my+3)]),m);c.ink(t,dk);c.put(t,'#fbf4ec');c.put(poly(smooth([(55,my+2.2),(61,my+3),(68.5,my+1.4),(66,my+5),(57,my+5)]),m),'#d9675c',t)
        c.put(stroke([(51.8,my-2),(53.4,my-1.2)],1.5,m),INK);c.put(stroke([(70.6,my-3.2),(72,my-4)],1.5,m),INK)
    if mo=='calm':
        c.put(stroke([(55,my),(61,my+.4),(67.5,my-.2)],1.1,m),dk)
    if mo=='smirk':
        c.put(stroke([(55,my+.6),(61,my+.8),(69,my-2.2)],1.2,m),dk);c.put(stroke([(68.6,my-2),(70,my-3)],1.1,m),dk)
    if mo=='open':
        t=poly(smooth([(56,my-1.4),(61.5,my-2),(67,my-1.8),(65,my+3.4),(61.4,my+4.6),(57.6,my+3)]),m);c.ink(t,dk);c.put(t,'#8d2f38');c.put(poly(smooth([(57.6,my+2),(61.4,my+1),(65.6,my+2),(61.4,my+5)]),m),'#e5857a',t)
    if mo not in('grin','open'):c.put(stroke([(59,my+4.6),(63.6,my+4.4)],1.1,m),sh)
    if p.get('blush'):
        for x0 in(45,76):
            for i in range(3):c.put(stroke([(x0+i*2.4+.8,y+8.6),(x0+i*2.4,y+10.8)],.7,m),'#ee8468',p['_face'])
    if p.get('freckles'):
        for x0,y0 in((45.5,9),(48.5,10.4),(51.5,9),(70,9.4),(73,10.6),(76,9)):c.put(poly([(x0,y+y0),(x0+1,y+y0),(x0+1,y+y0+1),(x0,y+y0+1)],m),sh)
class Hair:
    """Strands are laid one over another: each has a base tone, a shaded side and a dark edge; the silhouette gets ink."""
    def __init__(s,c,tones,m):s.c=c;s.t=tones;s.m=m;s.mask=np.zeros((N,N),bool);s.L=[]
    def mass(s,P,tone=1):
        a=poly(smooth(P),s.m);s.L.append((a,None,None,None,tone));s.mask|=a
    def lock(s,P,w,shine=None,tone=1,p=.75):
        q,mid=lockpoly(P,w,p=p);a=poly(q,s.m);C=np.array(mid);T=np.gradient(C,axis=0);T/=np.linalg.norm(T,axis=1)[:,None]+1e-9;n=np.stack([-T[:,1],T[:,0]],1)
        t=np.linspace(0,1,len(C));sg=1 if (n[len(n)//2]@np.array([.75,.66]))>0 else -1
        off=C+n*sg*(w*.12*(1-t))[:,None];edge=C+n*sg*(w*.75*(1-t)**.75)[:,None]
        shade=poly([tuple(z) for z in off]+[tuple(z) for z in edge[::-1]],s.m)&a
        hi=None
        if shine:
            i,j=[int(v*(len(C)-1)) for v in shine];o1=C-n*sg*(w*.36*(1-t)**.75)[:,None];o2=C-n*sg*(w*.06*(1-t)**.75)[:,None]
            hi=poly([tuple(z) for z in o1[i:j]]+[tuple(z) for z in o2[i:j][::-1]],s.m)&a if j-i>1 else None
        s.L.append((a,shade,hi,None,tone));s.mask|=a
    def draw(s):
        d,sh,b,h=s.t
        s.c.ink(s.mask)
        for a,shade,hi,_,tone in s.L:
            if shade is not None:s.c.put(grow(a)&~a&s.mask,d)
            s.c.put(a,(d,b,sh)[tone] if tone!=1 else b)
            if shade is not None:s.c.put(shade,sh)
            if hi is not None:s.c.put(hi,h)
