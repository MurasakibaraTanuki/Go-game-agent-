"""Пиксельные аватарки из бесплатного набора Sutemo «Male Character Sprite for Visual Novel».

Рядом нужен sutemo.png: превью с восемью персонажами в размере 1013x734 со страницы
https://sutemo.itch.io/male-character-sprite-for-visual-novel (в репозиторий исходник не кладём).
Запуск: python3 avatars.py --save <папка>
"""
import numpy as np, cv2, sys
from PIL import Image
SRC=cv2.cvtColor(cv2.imread('sutemo.png'),cv2.COLOR_BGR2RGB)[:, 1:]
HEADS={1:(133,51,222),2:(378,50,222),3:(630,50,222),4:(883,44,222),5:(129,402,570),6:(383,402,570),7:(643,402,572),8:(889,398,572)}
Z=230;N=150;CY=Z-50;TOP=16          # chin row inside the crop
INK=np.array([18,13,24])
hx=lambda h:np.array([int(h[i:i+2],16) for i in(1,3,5)],float)
def crop(i):
    x,t,ch=HEADS[i];lo,hi=(0,386) if i<=4 else (388,734);p=np.full((Z,Z,3),255,np.uint8)
    for r in range(Z):
        y=ch-CY+r
        if lo<=y<hi:
            x0=x-Z//2;a=max(0,x0);b=min(SRC.shape[1],x0+Z);p[r,a-x0:b-x0]=SRC[y,a:b]
    return p
def patch(dst,src,x0,x1,y0,y1):
    """Copies a part of the face; all heads share one template, so only the chin has to match."""
    c=Z//2;dst[CY+y0:CY+y1,c+x0:c+x1]=src[CY+y0:CY+y1,c+x0:c+x1]
def hsv(a):
    h=cv2.cvtColor((a/255).astype(np.float32),cv2.COLOR_RGB2HSV);return h[...,0],h[...,1],h[...,2]
def ramp(L,base,cols):
    """Four flat tones by brightness against the base tone of the source."""
    q=L/base;o=np.zeros(L.shape+(3,));o[:]=hx(cols[2]);o[q<.86]=hx(cols[1]);o[q<.5]=hx(cols[0]);o[q>1.12]=hx(cols[3]);return o
def build(p):
    a=crop(p['head'])
    for q in p.get('patch',[]):patch(a,crop(q[0]),*q[1:])
    S=4;A=cv2.resize(a,None,fx=S,fy=S,interpolation=cv2.INTER_CUBIC);A=cv2.bilateralFilter(A,9,28,7);H=Z*S
    h,s,v=hsv(A);L=A.astype(float)@np.array([.299,.587,.114]);yy,xx=np.mgrid[0:H,0:H];dy=(yy/S-CY);dx=(xx/S-Z/2)
    # background: white joined to the upper border
    w=(A.min(2)>=p.get('bgv',249)).astype(np.uint8);w[-1:]=0;n,lab=cv2.connectedComponents(w,connectivity=4)
    ids=set(lab[0][w[0]>0])|set(lab[:int(H*.72),0][w[:int(H*.72),0]>0])|set(lab[:int(H*.72),-1][w[:int(H*.72),-1]>0]);bg=np.isin(lab,list(ids-{0}))
    for K in p.get('holes',[]):
        t=lab[int((CY+K[1])*S),int((Z/2+K[0])*S)]
        if t:bg|=lab==t
    out=np.zeros((H,H,3));out[:]=INK
    body=(dy>16)|((dy>p.get('by',-8))&p['bt'](h,s,v,L,dx,dy))
    if p.get('hairover') is not None:body&=~p['hairover'](h,s,v,L,dx,dy)
    skin=(h<56)&(s>.045)&(s<p.get('smax',.5))&(v>.8)&~bg&~((dy>16)&(np.abs(dx)>p.get('neck',46)))
    if p.get('tee'):skin&=~((dy>18)&(h>28)&(v<.925))
    if p.get('blond'):skin&=dy>-94;skin&=~((h>33)&(s>.2))&~((v<.94)&(s>.28)&((dy<-62)|(np.abs(dx)>44))&~((np.abs(dx)>40)&(np.abs(dx)<62)&(dy>-68)))
    hairpix=~skin&~bg&~body
    turn=np.hypot((dx+16)/84,(dy+92)/92)+.05*np.sin(dx*.55)+.03*np.sin(dx*1.3)
    u8=np.where(hairpix,L,p['hbase']).astype(np.uint8);K=lambda w,q:cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(int(w*S),int(q*S)))
    inner=cv2.erode(hairpix.astype(np.uint8),K(7,7))>0;hi=cv2.dilate(np.where(inner&(dy<-88),u8,0).astype(np.uint8),K(1.6,7)).astype(float);lo=cv2.erode(u8,K(2.2,3)).astype(float);LL=np.where(hi>p['hbase']*p.get('hi',1.13),p['hbase']*1.2,np.minimum(lo,p['hbase']))*np.where(turn>.98,.8,1)
    out[hairpix]=ramp(LL,p['hbase'],p['hair'])[hairpix]
    if p.get('phones'):r=np.hypot(dx/74,(dy+67)/98);q=hairpix&(s<.2)&(((r>.9)&(r<1.05)&(dy<-60))|((np.abs(dx)>43)&(dy>-80)&(dy<-16)));out[q]=ramp(L,60,p['phones'])[q]
    # skin
    k=p['skin'];sk=np.zeros_like(out);sk[:]=hx(k[0]);red=(s>.2)&~((dx<-18)&(dx>-34)&(dy>-42)&(dy<-20));sh=np.zeros_like(hairpix);sh[7*S:,3*S:]=hairpix[:-7*S,:-3*S];red|=sh&(dy<-66)&(np.abs(dx)<46);red|=(dx>40-.012*(dy+45)**2)&(dy<-2)&(dy>-60)&(np.abs(dx)<60);sk[red]=hx(k[1]);out[skin]=sk[skin]
    # eyes
    ez=((np.abs(dx)-28)/17)**2+((dy+62)/12)**2<1;ez&=~bg
    if p.get('closed'):ez&=False
    if p.get('oneeye'):ez&=dx<0
    sm=((np.abs(dx)-28)/p.get('ir',13))**2+((dy+62)/12)**2<1;iris=ez&sm&(h>265)&(h<350)&(s>.12)&(L>24);t=np.zeros_like(out);t[:]=hx(p['iris'][1]);t[L>p.get('i1',50)]=hx(p['iris'][0]);t[L>p.get('i2',95)]=hx(p['iris'][2]);out[iris]=t[iris]
    out[ez&(s<.05)&(v>.86)]=hx('#f7f1ea');out[ez&~iris&(L<p.get('lash',70))]=INK;out[ez&~iris&~skin&(L>=p.get('lash',70))&~((s<.05)&(v>.86))]=hx(k[1])
    # brows, nose, mouth: thin dark lines on the face
    face=(np.abs(dx)<24)&(dy>-52)&(dy<-3);ln=face&~skin&~bg&(h<60)&(s>.2);out[ln]=hx(k[2]);
    m=(np.abs(dx)<21)&(dy>-36)&(dy<-8)
    if p.get('mouth')=='teeth':out[m&(s<.09)&(v>.8)]=hx('#fbf4ec')
    else:out[m&~bg]=hx(k[0])
    # crew-neck top under an open collar
    if 'crew' in p:
        e=dy-(24-.013*dx*dx);q=skin&(e>0)&(dy>8);out[q]=hx(p['crew'][0]);out[q&(e<3.4)]=hx(p['crew'][1]);out[q&(e<1.7)]=INK
    # clothes
    if 'cloth' in p:
        z=body&~skin&~bg;done=np.zeros((H,H),bool)
        for test,base,cols in p['cloth']:
            q=z&~done&test(h,s,v,L,dx,dy);out[q]=ramp(L,base,cols)[q];done|=q
    if p.get('fix'):p['fix'](out,dict(h=h,s=s,v=v,L=L,dx=dx,dy=dy,bg=bg,skin=skin,A=A))
    # contour lines of the source, kept dark after the reduction
    g=np.where(bg,255,L).astype(np.uint8);bh=cv2.morphologyEx(g,cv2.MORPH_BLACKHAT,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(4*S+1,4*S+1)))
    line=((bh>p.get('lt',46))&~bg&~iris).astype(np.float32)
    R=lambda x:cv2.resize(x.astype(np.float32)[TOP*S:],(N,N),interpolation=cv2.INTER_AREA)
    # every cell takes its most common flat colour
    flat=out.astype(int);key=(flat[...,0]<<16)|(flat[...,1]<<8)|flat[...,2];key[bg]=-1
    u,inv=np.unique(key,return_inverse=True);inv=inv.reshape(H,H);votes=np.stack([R(inv==i) for i in range(len(u))]);
    best=votes.argmax(0);col=np.array([[c>>16&255,c>>8&255,c&255] if c>=0 else [-1]*3 for c in u])[best]
    empty=R(bg)>.5;res=np.zeros((N,N,3));res[:]=hx(p['bg']);res[~empty]=col[~empty]
    bad=(res<0).any(2);res[bad]=INK
    ln=(R(line)>.3)&~empty;isskin=np.abs(res-hx(k[0])).sum(2)+0<2;isskin|=np.abs(res-hx(k[1])).sum(2)<2
    dark=res*.36+INK*.5;res[ln&~isskin]=dark[ln&~isskin];yy2=np.arange(N)[:,None]*(Z-TOP)/N+TOP-CY;res[ln&isskin&(yy2>-14)&(yy2<12)]=hx(k[2]);
    e4=np.zeros((N,N),bool);e4[1:]|=empty[:-1];e4[:-1]|=empty[1:];e4[:,1:]|=empty[:,:-1];e4[:,:-1]|=empty[:,1:]
    res[e4&~empty]=INK;f=~empty;g4=np.zeros((N,N),bool);g4[1:]|=f[:-1];g4[:-1]|=f[1:];g4[:,1:]|=f[:,:-1];g4[:,:-1]|=f[:,1:];res[g4&empty]=INK
    draw(res,p)
    return res.clip(0,255).astype(np.uint8)
G=lambda dx,dy:(int(round((Z/2+dx)*N/Z)),int(round((CY-TOP+dy)*N/(Z-TOP))))
def draw(res,p):
    """Mouth (and, where asked, brows) are set by hand, pixel by pixel."""
    k=p['skin'];x,y=G(0,-23);D=hx(k[2]);M=hx(k[1])
    def dot(pts,c):
        for a,b in pts:res[y+b,x+a]=c
    kind=p.get('mouth','smile')
    if kind=='smile':dot([(-6,-1),(-5,0),(5,0),(6,-1)]+[(a,1) for a in range(-4,5)],D);dot([(-1,4),(0,4),(1,4)],M)
    if kind=='half':dot([(a,0) for a in range(-4,3)]+[(3,-1),(4,-1),(5,-2)],D);dot([(-1,3),(0,3)],M)
    if kind=='calm':dot([(a,0) for a in range(-4,5)]+[(-5,-1),(5,-1)],D);dot([(-1,3),(0,3),(1,3)],M)
    if kind=='open':
        dot([(a,-1) for a in range(-6,7)]+[(-6,0),(6,0),(-5,1),(5,1),(-4,2),(4,2)]+[(a,3) for a in range(-3,4)],D);dot([(a,0) for a in range(-5,6)],hx('#fbf4ec'));dot([(a,1) for a in range(-4,5)]+[(a,2) for a in range(-3,4)],hx('#b8483f'))
LIGHT=('#fdcf9f','#eb9f74','#a5503f');TAN=('#efb283','#cd8258','#8e4632');DEEP=('#b67a52','#8f5638','#552b1e');FAIR=('#ffdcb8','#efab86','#b05d50')
anyc=lambda *a:np.ones_like(a[0],bool);white=lambda h,s,v,L,dx,dy:(s<.14)&(L>150)
CAST=[
dict(id='jacket',mouth='smile',bt=lambda h,s,v,L,dx,dy:((h>200)&(h<265)&(s>.3))|((s<.14)&(L>150)),name='В пиджаке',head=1,bg='#2b6c69',skin=LIGHT,hbase=88,hair=('#2a1414','#4f271f','#7a3f2c','#b4714b'),iris=('#7a4a2a','#3d2013','#c08a52'),cloth=[(lambda h,s,v,L,dx,dy:(s>.5)&((h>335)|(h<12)),100,('#8a8f9c','#c3c4cc','#e3ded8','#f3eee6')),(white,235,('#8a8f9c','#c3c4cc','#f3eee6','#fbf8f2')),(anyc,58,('#1c2134','#2d3654','#41507a','#5b6d9c'))]),
dict(id='headphones',mouth='half',bt=lambda h,s,v,L,dx,dy:(s<.14)&(L>150),name='С наушниками',phones=('#17141c','#41404d','#8a8a99','#dcd8dc'),head=2,patch=[(1,-22,22,-36,-6)],bg='#bd5745',skin=TAN,hbase=62,hair=('#0e0d15','#1d1d2b','#34354b','#686c8d'),iris=('#4d7382','#1f343f','#8fb9c2'),cloth=[(white,235,('#2c5b57','#3d7b74','#57a097','#7cc0b4')),(anyc,60,('#16302f','#2c5b57','#3d7b74','#57a097'))]),
dict(id='hoodie',lash=165,crew=('#f3eee6','#c3c4cc'),mouth='calm',bt=lambda h,s,v,L,dx,dy:s>.58,name='В худи',head=3,bg='#3f4289',skin=LIGHT,hbase=88,hair=('#1c1310','#3a2a20','#5f4632','#957455'),iris=('#5c7f4a','#2b3f24','#a3c07a'),cloth=[(anyc,72,('#4a2f12','#a8691f','#dc9a35','#f3c264'))]),
dict(id='vest',hi=1.03,mouth='half',by=-10,bt=lambda h,s,v,L,dx,dy:(s<.14)&(L>150)|((s<.2)&(L<90)),name='В жилете',head=4,bg='#5d3f63',skin=FAIR,blond=True,hbase=237,hair=('#7a4a22','#c98b3c','#f0c263','#fde9a6'),iris=('#4a7fa6','#1f3d57','#93c1dc'),cloth=[(white,235,('#8a8f9c','#c3c4cc','#f3eee6','#fbf8f2')),(anyc,60,('#1a1b24','#2a2c3a','#434659','#666a82'))]),
dict(id='scarf',mouth='open',neck=0,by=-16,bt=lambda h,s,v,L,dx,dy:(s<.25)&(L<110),name='В шарфе',head=5,patch=[(8,-22,22,-36,-9)],bg='#7a93a8',skin=LIGHT,hbase=122,hair=('#3e1210','#8c2f22','#c4502f','#ea8b58'),iris=('#4f8a5b','#223f2b','#9cc98c'),cloth=[(lambda h,s,v,L,dx,dy:(h>15)&(h<50)&(L>120),215,('#4b3a30','#8c705a','#c4a384','#dcc3a6')),(white,235,('#8a8f9c','#c3c4cc','#f3eee6','#fbf8f2')),(anyc,50,('#1c2a4a','#2c4272','#42609c','#6d8cc4'))]),
dict(id='track',hi=1.045,crew=('#f3eee6','#c3c4cc'),mouth='teeth',closed=1,by=-22,bt=lambda h,s,v,L,dx,dy:(s>.55)|((s<.14)&(L>150)&(dy>4)),name='В олимпийке',head=6,bg='#c97a2b',skin=DEEP,hbase=226,hair=('#0f0b10','#1f171d','#382a30','#6a5258'),iris=('#5c3824','#2c1a12','#8a5a3a'),cloth=[(white,235,('#8a8f9c','#c3c4cc','#f3eee6','#fbf8f2')),(anyc,66,('#12302a','#1f5145','#2f7a66','#55a38c'))]),
dict(id='long',hi=1.045,mouth='smile',oneeye=1,by=-4,bt=lambda h,s,v,L,dx,dy:(L<100)|((np.abs(dx)<34)&(dy>5)),hairover=lambda h,s,v,L,dx,dy:(L>105)&(np.abs(dx)>34)&(np.abs(dx)<75)&(dy<45),name='С длинной чёлкой',head=7,bg='#2f5a48',skin=FAIR,hbase=226,hair=('#14101f','#2b2540','#47406a','#8178ab'),iris=('#6b52a0','#2f2350','#a892d6'),cloth=[(white,235,('#8a8f9c','#c3c4cc','#f3eee6','#fbf8f2')),(anyc,58,('#1d1517','#3a2a2c','#5b4344','#836566'))]),
dict(id='blazer',lash=165,crew=('#a9523a','#7d3526'),mouth='smile',by=-6,bt=lambda h,s,v,L,dx,dy:L<110,name='В круглых очках',head=8,bg='#d0a23c',skin=TAN,hbase=62,hair=('#121017','#2a2830','#4a4850','#8b8890'),iris=('#6d4a30','#36231a','#a97c52'),cloth=[(lambda h,s,v,L,dx,dy:(h>15)&(h<60)&(L>110),205,('#4a1c18','#7d3526','#a9523a','#c97a5a')),(anyc,60,('#1b1d2c','#2b2f47','#434a6c','#636c94'))]),
]
if __name__=='__main__':
    ims=[Image.fromarray(build(p)).resize((600,600),0) for p in CAST];o=Image.new('RGB',(2400,1200))
    for i,im in enumerate(ims):o.paste(im,(i%4*600,i//4*600))
    o.save('/tmp/pix.png')

    ref=[]
    if ref:
        c=Image.new('RGB',(2400,600));[c.paste(q,(k*600,0)) for k,q in enumerate([ref[0],ims[0],ref[1],ims[5]])];c.save('/tmp/cmp.png')
    if '--save' in sys.argv:
        import json,os
        d=sys.argv[sys.argv.index('--save')+1];up='/tmp/avatars-x4';os.makedirs(up,exist_ok=True);atlas=Image.new('RGB',(600,300))
        for i,(p,im) in enumerate(zip(CAST,ims)):
            q=im.resize((150,150),0);print(p['id'],len(q.getcolors(9999)));q.save(f"{d}/{p['id']}.png");atlas.paste(q,(i%4*150,i//4*150));im.save(f"{up}/{p['id']}.png")
        atlas.save(f'{d}/atlas.png');o.save(f'{up}/player-avatars.png')
        json.dump([dict(id=p['id'],name=p['name'],slot=i) for i,p in enumerate(CAST)],open(f'{d}/avatars.json','w'),ensure_ascii=False,indent=2)
