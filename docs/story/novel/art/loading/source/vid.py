import subprocess,os,sys
from PIL import Image,ImageFilter
W,H=432,936
R='/tmp/maple/';fps=24
logo=Image.open('/home/user/Go-game-agent-/docs/story/novel/art/logo.png').convert('RGBA')
s=W*.89/1328;lw,lh=round(1328*s),round(932*s);logo=logo.resize((lw,lh),1)
ox,oy=787*s,294*s;rad=68*s
al=logo.getchannel('A')
def over(im,sx,sy,a):
    """название с камнем в точке sx,sy"""
    L=logo.copy();L.putalpha(al.point(lambda v:int(v*a)));x,y=round(sx-ox),round(sy-oy)
    sh=Image.new('L',(W,H));sh.paste(al,(x,y));sh=sh.filter(ImageFilter.GaussianBlur(26)).point(lambda v:int(min(255,v*1.5)*a*.62))
    im=Image.composite(Image.new('RGB',(W,H),(12,10,24)),im,sh);im.paste(L,(x,y),L);return im
SX,SY=float(sys.argv[1])*W,float(sys.argv[2])*H   # камень на доске
MX,MY=.054*W+ox-0,(58+0)/806*H+oy                  # камень в названии на главном экране
pl=[Image.open(f'/tmp/logo/s{i}.png').convert('RGB').resize((W,H),1) for i in(1,2,3)]
ease=lambda u:(lambda v:v*v*(3-2*v))(max(0,min(1,u)))
os.makedirs(R+'o',exist_ok=True);n=0
last=None
for f in range(round(7.8*fps)):
    t=f/fps
    if t<=5.0: last=Image.open(R+f'f/{f:03d}.png').convert('RGB')
    im=last
    if t>5.0: im=Image.blend(im,pl[0],ease((t-5.0)/.8))
    if t>6.0: im=Image.blend(pl[0],pl[1],ease((t-6.0)/.4))
    if t>6.6: im=Image.blend(pl[1],pl[2],ease((t-6.6)/.6))
    a=ease((t-3.3)/1.0);k=ease((t-5.0)/.9)
    if a>0: im=over(im,SX+(MX-SX)*k,SY+(MY-SY)*k,a)
    im.save(R+f'o/{f:03d}.png')
subprocess.run(['ffmpeg','-y','-loglevel','error','-framerate',str(fps),'-i',R+'o/%03d.png','-c:v','libx264','-pix_fmt','yuv420p','-crf','17','-movflags','+faststart',R+'preview.mp4'],check=True)
