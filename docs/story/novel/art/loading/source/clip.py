"""Пиксельный ролик загрузки: 270x585, 12 кадров в секунду, увеличение ровно в 4 раза."""
from px import *
import px,subprocess,shutil
W,H=270,585;FPS=12;K=4
A=Scene(W,H);px.setpal([A.frame(t) for t in(.9,2.6,4.7)])
def pixlogo(src,w):
    s=w/1328;n=np.asarray(Image.open(src).convert('RGBA').resize((w,round(932*s)),Image.BOX)).astype(float)
    return n[...,:3].astype(np.uint8),n[...,3]>110,s
RGB,AL,s=pixlogo(HERE+'../../logo.png',240);LH,LW=AL.shape;SXL,SYL=round(787*s),round(294*s)
BY=np.array([[0,8,2,10],[12,4,14,6],[3,11,1,9],[15,7,13,5]])/16+.03
yy,xx=np.mgrid[0:LH,0:LW];DS=np.hypot(xx-SXL,yy-SYL);DS=DS/DS.max()
def title(im,x,y,a):
    """буквы проступают от камня, как круг; сетка точек вместо прозрачности"""
    if a<=0:return im
    v=np.asarray(im).copy();m=AL&(((a*1.5-DS)*3>BY[yy%4,xx%4])|(DS*max(1,1)<.055));M=np.zeros((H,W),bool);C=np.zeros((H,W,3),np.uint8)
    y0,y1,x0,x1=max(y,0),min(y+LH,H),max(x,0),min(x+LW,W);M[y0:y1,x0:x1]=m[y0-y:y1-y,x0-x:x1-x];C[y0:y1,x0:x1]=RGB[y0-y:y1-y,x0-x:x1-x]
    o=dil(M)&~M;v[o]=[12,10,24];sh=np.zeros_like(M);sh[2:,1:]=(M|o)[:-2,:-1];sh&=~(M|o);v[sh]=(v[sh]*.45).astype(np.uint8);v[M]=C[M];return Image.fromarray(v)
def dissolve(a,b,u):
    """переход точками 4x4"""
    if u<=0:return a
    if u>=1:return b
    m=np.tile(BY,(H//4+1,W//4+1))[:H,:W]<u;m=m.repeat(K,0).repeat(K,1)[...,None];return Image.fromarray(np.where(m,np.asarray(b),np.asarray(a)))
if __name__=='__main__':
    sx,sy=A.proj((0,.1,0));X0,Y0=round(sx)-SXL,round(sy-1)-SYL;X1,Y1=round(.054*W),round(58/806*H)
    pl=[Image.open(HERE+f's{i}.png').convert('RGB').resize((W*K,H*K),1) for i in(1,2,3)]
    shutil.rmtree('o',ignore_errors=True);os.makedirs('o')
    for f in range(round(8.2*FPS)):
        t=f/FPS;im=px.finish(A.frame(min(t,5.4))).resize((W*K,H*K),0)
        im=dissolve(im,pl[0],(t-5.0)/.7);im=dissolve(im,pl[1],(t-6.1)/.4);im=dissolve(im,pl[2],(t-6.7)/.5)
        a=min(1,(t-3.2)/1.1);k=float(ease((t-5.0)/.9))
        if a>0:
            # название рисуется на своей сетке, затем увеличивается вместе с ней
            x,y=round(X0+(X1-X0)*k),round(Y0+(Y1-Y0)*k)
            z=np.zeros((H,W,3),np.uint8)
            lo=title(Image.fromarray(z+1),x,y,a);q=np.asarray(lo);ch=(q!=1).any(-1);b=np.asarray(im).copy();mk=ch.repeat(K,0).repeat(K,1);b[mk]=q.repeat(K,0).repeat(K,1)[mk]
            shm=((q==0).all(-1)).repeat(K,0).repeat(K,1);b[shm]=(np.asarray(im)[shm]*.45).astype(np.uint8);im=Image.fromarray(b)
        im.save(f'o/{f:03d}.png')
    subprocess.run(['ffmpeg','-y','-loglevel','error','-framerate',str(FPS),'-i','o/%03d.png','-vf','fps=24','-c:v','libx264','-pix_fmt','yuv420p','-crf','14','-movflags','+faststart','clip.mp4'],check=True)
    L=[0,18,24,36,42,50,58,63,68,97];S=Image.new('RGB',(272*5,590*2))
    for i,f in enumerate(L):S.paste(Image.open(f'o/{f:03d}.png').resize((W,H),0),(272*(i%5),590*(i//5)))
    S.save('sheet.png')
    strip=Image.new('RGB',(272*5-2,H))
    for i,f in enumerate((11,20,30,50,97)):strip.paste(Image.open(f'o/{f:03d}.png').resize((W,H),0),(272*i,0))
    strip.resize((strip.width*2,H*2),0).save('strip.png')
