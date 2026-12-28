#!/usr/bin/env python3
"""Check packaged visual references, paragraph counts, and image geometry."""
import collections, hashlib, json, re, subprocess
from compile_novel_review import story_versions, conditional_versions
from novel_teaching_board import positions
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/'assets/novel'
m=json.loads((ROOT/'manifest.json').read_text());s=json.loads((ROOT/'story.json').read_text());c=json.loads((ROOT/'cues.json').read_text())
assert c['storyVersion']==s['version']
assert c['storySha256']==hashlib.sha256((ROOT/'story.json').read_bytes()).hexdigest()
assert set(c['scenes'])==set(s['scenes'])
assert c['reviewRevision']=='manual-stage-v1'
assert c['reviewSourceSha256']==hashlib.sha256((ROOT.parents[1]/'novel-review/stage.txt').read_bytes()).hexdigest()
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
teaching=positions()
for bg in m['backgrounds'].values():
    image(bg['file'])
    if 'sourceSha256' in bg:
        src=ROOT.parents[1]/bg['source']
        assert src.is_file() and hashlib.sha256(src.read_bytes()).hexdigest()==bg['sourceSha256'],src
        assert bg['boardState'] in ('empty','active','none')
    if 'teachingBoard' in bg:
        t=bg['teachingBoard']
        assert t['position'] in teaching and t['source']=='teaching_positions.json'
        x,y,w,h=t['rect']
        assert x>=0 and y>=0 and w>0 and h>0
        assert bg['presenter'] is None or bg['presenter'] in m['characters']
for avatar in m['avatars']:image(avatar['file'])
for group in ('portraits','props','poses'):
    for id,asset in m.get(group,{}).items():
        image(asset['file'],asset['size'],asset.get('transparent',False))
        if 'sourceSha256' in asset:
            src=ROOT.parents[1]/asset['source']
            assert src.is_file() and hashlib.sha256(src.read_bytes()).hexdigest()==asset['sourceSha256'],src
        if group=='poses':assert asset['character'] in m['characters'],id
counts=collections.Counter(); outfits=collections.Counter(); emotions=collections.Counter()
for i,scene in s['scenes'].items():
    versions=story_versions(scene)
    conditions={v:(t,pos) for v,t,pos in conditional_versions(scene)}
    assert set(versions)|set(conditions)==set(c['scenes'][i]),i
    for v,(t,pos) in conditions.items():
        frames=c['scenes'][i][v]
        assert len(frames)==len(re.split(r'\n\n+',t)),(i,v)
        base=c['scenes'][i]['text']
        anchor=(0 if pos=='before' else len(base)-1 if pos=='after' else next(j for j,p in enumerate(re.split(r'\n\n+',scene['text'])) if '[тут]' in p))
        for frame in frames:
            assert frame=={'background':base[anchor]['background'],'cast':[],'reviewStatus':'conditional_inherited'},(i,v)
        counts['conditionalVariants']+=1
        counts['conditionalFrames']+=len(frames)
    for v,t in versions.items():
        frames=c['scenes'][i][v];assert len(frames)==len(re.split(r'\n\n+',t)),(i,v)
        counts['variants']+=1
        for frame in frames:
            counts['frames']+=1
            assert frame['background'] in m['backgrounds'] and 'reviewStatus' not in frame,(i,v)
            cast=frame['cast'];assert len(cast)<=3 and len({a['character'] for a in cast})==len(cast)
            for a in cast:
                ch=m['characters'][a['character']]
                assert a['head'] in ch['heads'] and a['body'] in ch['bodies'],(i,v,a)
                if 'pose' in a:
                    assert m['poses'][a['pose']]['character']==a['character']
                    assert all(0<a[k]<=1 for k in ('stageX','stageHeight','floorY'))
                emotions[a['head']]+=1;outfits[ch['bodies'][a['body']]['outfit']]+=1
                if i in ('230','231','232','233','234','235'):assert ch['bodies'][a['body']]['outfit']=='winter'
# Verify exact cases requested by the editor.
assert c['scenes']['098']['text'][0]['background']=='hall_cleared'
assert c['scenes']['265']['text'][0]['background']=='cafe_winter_day'
assert c['scenes']['278']['text'][0]['cast'][0]['body']=='winter-bag'
assert c['scenes']['284']['text'][0]['background']=='office_old'
assert c['scenes']['152']['text'][-1]['background']=='hall_empty_winter'
assert c['scenes']['206']['text'][0]['background']=='school_review'
assert c['scenes']['206']['text'][10]['background']=='school_review_empty'
assert m['backgrounds']['school_yuki_lecture']['presenter']=='yuki'
assert m['backgrounds']['school_yuki_lecture']['teachingBoard']['position']=='alphago_lee_sedol_game4_move78'
assert m['backgrounds']['school_review']['presenter']=='nana'
assert all(any(a['character']=='nana' and a.get('pose')=='nana_pointing_no_earrings' for a in f['cast']) for f in c['scenes']['206']['text'][:10])
assert c['scenes']['128']['text'][2]['background']=='school_yuki_private'
assert c['scenes']['128']['text'][2]['cast'][0]['pose']=='yuki_pointing'
assert c['scenes']['040']['text'][27]['background']=='school_closing_autumn'
assert all(c['scenes'][i]['text'][0]['background']=='fair_market_day' for i in ('230','231','232','233','234','235'))
assert c['scenes']['293']['text'][5]['background']=='station_winter_night'
assert c['scenes']['001']['text'][0]['background']=='school_rain'
assert c['scenes']['070']['text'][0]['background']=='cafe_after_close'
assert c['scenes']['124']['text'][13]['background']=='museum_covered'
assert c['scenes']['124']['text'][15]['background']=='museum'
assert c['scenes']['265']['text'][1]['cast'][0]['pose']=='kei_seated_back'
assert c['scenes']['291']['text'][0]['cast'][0]['pose']=='sota_door'
assert c['scenes']['230']['text'][10]['background']=='fair_prize_booth'
for id in ('courier','ono','riku','fujita','thomas','midori','saki','isikawa','candy','twins','chestnut','student'):
    assert id in m['portraits'],id
assert len(m['props'])==31 and len(m['poses'])==4
assert c['scenes']['294']['text'][0]['background']=='office_new'
assert counts['variants']==c['counts']['manualVariants']==338
assert counts['frames']==c['counts']['manualFrames']==3535
assert counts['conditionalVariants']==c['counts']['conditionalVariants']
assert counts['conditionalFrames']==c['counts']['conditionalFrames']
assert set(str(x.relative_to(ROOT)) for x in ROOT.rglob('*.webp'))==files
print(f"OK: {len(s['scenes'])} scenes; {counts['variants']} text variants; {counts['frames']} frames; {len(files)} images; 324 possible head/body combinations.")
print(f"Conditional previews: {counts['conditionalVariants']} variants, {counts['conditionalFrames']} paragraphs (inherited backgrounds, not manually directed).")
print('Explicit emotion cues:',dict(emotions));print('Story wardrobes:',dict(outfits))
