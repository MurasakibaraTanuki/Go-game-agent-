"""A playable preview of the scenes that already have decisions and staging.

    python3 docs/story/novel/build.py && python3 docs/story/novel/preview/make.py /tmp/preview

Pictures come from the branch art/seventh-board-scenes and are made small. This is only for reading, the game itself is in the app.
"""
import io,json,subprocess,sys
from pathlib import Path
from PIL import Image
ROOT=Path(__file__).resolve().parent.parent;sys.path.insert(0,str(ROOT));import beats as BEATS;OUT=Path(sys.argv[1]);(OUT/'art').mkdir(parents=True,exist_ok=True)
book=json.loads((ROOT/'dist/Seventh_Board_Novel.json').read_text(encoding='utf-8'));art=json.loads((ROOT/'art/drawings.json').read_text(encoding='utf-8'))
scenes={k:{a:b for a,b in s.items() if a in('title','text','voices','choices','show','beats','when','historyInserts')} for k,s in book['scenes'].items() if 'show' in s}
need=set()
def frames(o):
    if isinstance(o,dict):
        if 'bg' in o and 'stand' in o: need.update([o['bg'],*o['stand']])
        if o.get('window'): need.update(['rin','nana','mio','aya','yuki','kei','sota','jun','mori','nana-headset','boss'])
        for v in o.values(): frames(v)
    elif isinstance(o,list):
        for v in o: frames(v)
frames(scenes)
until={n:art['todo'][n]['until'] for n in need if n in art['todo']};files={**art['bg'],**art['figures']};used=sorted({until.get(n,n) for n in need})
for n in used:
    to=OUT/'art'/(n+'.webp')
    if to.exists(): continue
    raw=subprocess.run(['git','show','origin/art/seventh-board-scenes:'+files[n]],capture_output=True,check=True,cwd=ROOT).stdout if n in files else (ROOT/'art'/(n+'.png')).read_bytes()
    im=Image.open(io.BytesIO(raw));fig=n in art['figures'];im=im.convert('RGBA' if fig else 'RGB');im.thumbnail((700,1050) if fig else (1280,900));im.save(to,quality=82,method=4)
(OUT/'book.json').write_text(json.dumps(dict(start=book['start'],card=dict(scene=book['card']['scene'],styles=book['card']['styles']),games={k:1 for k in book['games']},scenes=scenes,person=BEATS.FIGURE,until=until,art=used),ensure_ascii=False),encoding='utf-8')
(OUT/'index.html').write_text((ROOT/'preview/player.html').read_text(encoding='utf-8'),encoding='utf-8')
print(len(scenes),'scenes,',len(used),'pictures,',sum(f.stat().st_size for f in OUT.rglob('*') if f.is_file())//1024,'KB')
