#!/usr/bin/env python3
"""Check packaged visual references, paragraph counts, and image geometry."""
import collections, hashlib, json, re, subprocess
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/'assets/novel'
m=json.loads((ROOT/'manifest.json').read_text());s=json.loads((ROOT/'story.json').read_text());c=json.loads((ROOT/'cues.json').read_text())
assert c['storyVersion']==s['version']
assert c['storySha256']==hashlib.sha256((ROOT/'story.json').read_bytes()).hexdigest()
assert set(c['scenes'])==set(s['scenes'])
assert len(m['characters'])==9
files=set()
def image(path,size=None,transparent=False):
    assert path not in files,path
    files.add(path)
    f=ROOT/path
    assert f.is_file(),path
    w,h,channels,opaque=subprocess.check_output(['magick','identify','-format','%w|%h|%[channels]|%[opaque]',str(f)],text=True).split('|')
    if size:assert [int(w),int(h)]==size,(path,w,h,size)
    if transparent:assert 'a' in channels and opaque.lower()=='false',(path,channels,opaque)
for n,ch in m['characters'].items():
    assert len(ch['heads'])==len(ch['bodies'])==6,n
    assert ch['canvas']==[512,800] and ch['floor']==780,n
    for k,head in ch['heads'].items():image(head['file'],head['size'],True)
    for k,body in ch['bodies'].items():
        image(body['file'],body['size'],True)
        x,y=body['position'];w,h=body['size'];assert 0<=x and 0<=y and x+w<=512 and y+h<=800,(n,k)
        for head in ch['heads'].values():
            hx,hy=[a-b for a,b in zip(body['headAnchor'],head['anchor'])]
            hw,hh=head['size'];assert 0<=hx and 0<=hy and hx+hw<=512 and hy+hh<=800,(n,k)
for bg in m['backgrounds'].values():image(bg['file'])
for avatar in m['avatars']:image(avatar['file'])
counts=collections.Counter(); outfits=collections.Counter(); emotions=collections.Counter()
for i,scene in s['scenes'].items():
    versions={'text':scene['text']}
    if scene.get('again'):versions['again']=scene['again']
    for j,eye in enumerate(scene.get('eyes',[])):versions[f'eyes:{j}']=eye['text']
    assert set(versions)==set(c['scenes'][i]),i
    for v,t in versions.items():
        frames=c['scenes'][i][v];assert len(frames)==len(re.split(r'\n\n+',t)),(i,v)
        counts['variants']+=1
        for frame in frames:
            counts['frames']+=1
            assert frame['background'] is None or frame['background'] in m['backgrounds'],(i,v)
            cast=frame['cast'];assert len(cast)<=3 and len({a['character'] for a in cast})==len(cast)
            for a in cast:
                ch=m['characters'][a['character']]
                assert a['head'] in ch['heads'] and a['body'] in ch['bodies'],(i,v,a)
                emotions[a['head']]+=1;outfits[ch['bodies'][a['body']]['outfit']]+=1
                if i in ('230','231','232','233','234','235'):assert ch['bodies'][a['body']]['outfit']=='winter'
# Verify exact cases requested by the editor.
assert c['scenes']['098']['text'][0]['background']=='hall_empty_autumn'
assert c['scenes']['265']['text'][0]['background']=='cafe_empty_winter'
assert c['scenes']['278']['text'][0]['cast'][0]['body']=='winter-bag'
assert c['scenes']['284']['text'][0]['background'] is None
assert set(str(x.relative_to(ROOT)) for x in ROOT.rglob('*.webp'))==files
print(f"OK: {len(s['scenes'])} scenes; {counts['variants']} text variants; {counts['frames']} frames; {len(files)} images; 324 possible head/body combinations.")
print('Explicit emotion cues:',dict(emotions));print('Story wardrobes:',dict(outfits))
