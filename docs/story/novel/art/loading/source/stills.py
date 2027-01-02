"""Кадры и чистые ролики без названия: стоячий 270x585 x4, лежачий 468x216 x5."""
from px import *
import px,subprocess,shutil
TT=(.9,2.0,5.4)
A=Scene(270,585);px.setpal([A.frame(t) for t in(.9,2.6,4.7)])
def go(S,n,K):
    for i,t in enumerate(TT):px.finish(S.frame(t)).resize((S.W*K,S.H*K),0).save(f'out/pixel-loading-{i+1}-{n}.png',optimize=True)
    shutil.rmtree('c',ignore_errors=True);os.makedirs('c')
    for f in range(66):px.finish(S.frame(min(f/12,5.4))).resize((S.W*K,S.H*K),0).save(f'c/{f:03d}.png')
    subprocess.run(['ffmpeg','-y','-loglevel','error','-framerate','12','-i','c/%03d.png','-c:v','libx264','-pix_fmt','yuv420p','-crf','16','-movflags','+faststart',f'out/pixel-loading-{n}.mp4'],check=True)
os.makedirs('out',exist_ok=True);go(A,'tall',4)
B=Scene(468,216);px.setpal([B.frame(t) for t in(.9,2.6,4.7)]);go(B,'wide',5)
