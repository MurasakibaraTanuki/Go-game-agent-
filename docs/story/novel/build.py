"""Build and exhaustively validate the offline gamebook. Python 3.10+."""
from pathlib import Path
from functools import lru_cache
import json, re, html
from collections import Counter
ROOT=Path(__file__).parent
OUT=ROOT/'dist'
OUT.mkdir(exist_ok=True)
SCENES={}
pattern=re.compile(r'^(\d{3})(?:\?(\d{3}):(\d{3}))?(?:@(\d{3}(?:,\d{3})*))?(?:!(\d{3}(?:,\d{3})*))?$')
for f in sorted(ROOT.glob('[0-9]*.txt')):
    for chunk in re.split(r'^@@ ',f.read_text(encoding='utf-8'),flags=re.M)[1:]:
        header,*lines=chunk.strip().splitlines()
        sid,title=header.split(' | ',1)
        if sid in SCENES: raise ValueError(f'duplicate {sid}')
        choices=[];body=[]
        for line in lines:
            if line.startswith('-> '):
                rule,label=line[3:].split(' | ',1)
                m=pattern.fullmatch(rule)
                if not m: raise ValueError((sid,line))
                dest,condition,alt,req,forbid=m.groups()
                choices.append(dict(to=dest,label=label,ifVisited=condition,otherwise=alt,requires=req.split(',') if req else [],forbids=forbid.split(',') if forbid else []))
            else: body.append(line)
        SCENES[sid]={'title':title,'text':'\n'.join(body).strip(),'choices':choices,'source':f.name}
assert set(SCENES)=={f'{i:03d}' for i in range(1,len(SCENES)+1)}
FLAGS=set()
for sid,s in SCENES.items():
    if not s['choices']: assert '[КОНЕЦ' in s['text'],sid
    for c in s['choices']:
        for flag in [c['ifVisited'],*c['requires'],*c['forbids']]:
            if flag: FLAGS.add(flag)
        for dest in [c['to'],c['otherwise']]:
            if dest: assert dest in SCENES,(sid,dest)
assert FLAGS<=SCENES.keys()
bits={flag:1<<i for i,flag in enumerate(sorted(FLAGS))}
def available(sid,mask):
    for c in SCENES[sid]['choices']:
        if all(mask&bits[x] for x in c['requires']) and not any(mask&bits[x] for x in c['forbids']):
            yield c['otherwise'] if c['ifVisited'] and not mask&bits[c['ifVisited']] else c['to']
reached=set();ends=set();active=set();counts=Counter()
def words(s): return len(re.findall(r'\b[\w-]+\b',s['text']))
@lru_cache(None)
def walk(sid,mask,school=False,romance=False):
    if sid in active: raise ValueError(f'cycle: {sid}')
    active.add(sid);reached.add(sid)
    school=school or sid in ('163','164','165')
    romance=romance or sid in ('036','052','076','096','135')
    choices=list(available(sid,mask))
    w=words(SCENES[sid])
    if not choices:
        assert not SCENES[sid]['choices'],f'deadend {sid}'
        assert school,f'no school resolution {sid}'
        ends.add(sid);result=(1,1,1,w,w)
    else:
        assert len(choices)==len(set(choices)),(sid,'duplicate destination',choices)
        children=[walk(x,mask|bits.get(x,0),school,romance) for x in choices]
        result=(sum(c[0] for c in children),1+min(c[1] for c in children),1+max(c[2] for c in children),w+min(c[3] for c in children),w+max(c[4] for c in children))
    active.remove(sid)
    return result
paths,short,long,minwords,maxwords=walk('001',bits.get('001',0))
assert reached==SCENES.keys(),sorted(SCENES.keys()-reached)
stats=dict(scenes=len(SCENES),words=sum(map(words,SCENES.values())),terminalScenes=sorted(ends),pathCount=paths,minScenes=short,maxScenes=long,minWords=minwords,maxWords=maxwords,states=walk.cache_info().currsize)
print(json.dumps(stats,ensure_ascii=False,indent=2))
variants=json.loads((ROOT/'epilogue_variants.json').read_text())
groups={'rin':['040','118'],'nana':['060','121'],'mio':['080','119'],'aya':['100','120'],'yuki':['139','140'],'go':['112']}
for group,ids in groups.items():
    for sid in ids: SCENES[sid]['variants']=variants[group]
data={'title':'Седьмая доска','version':'2.0-draft','start':'001','scenes':SCENES,'stats':stats}
(OUT/'Seventh_Board_Novel.json').write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
(OUT/'validation.json').write_text(json.dumps(stats,ensure_ascii=False,indent=2)+'\n')
# No external assets, no network access and no AI; local state is only reading history.
template=(ROOT/'reader_template.html').read_text(encoding='utf-8')
payload=json.dumps(data,ensure_ascii=False,separators=(',',':')).replace('</','<\\/')
(OUT/'Seventh_Board_Novel.html').write_text(template.replace('/*__NOVEL_DATA__*/',payload),encoding='utf-8')
# Manuscript as markdown with visible conditions for review.
out=['# Седьмая доска\n','Полная интерактивная рукопись. Для прохождения откройте автономный HTML.\n']
for sid,s in SCENES.items():
    out.extend([f'\n## {sid}. {s["title"]}\n',s['text']+'\n'])
    for condition,variant in s.get('variants',{}).items():
        out.append(f'\nВставка после {condition}: {variant}\n')
    for c in s['choices']:
        trail=f' → {c["to"]}'
        if c['ifVisited']: trail+=f' (если пройдена {c["ifVisited"]}; иначе {c["otherwise"]})'
        if c['requires']: trail+='; только после '+', '.join(c['requires'])
        if c['forbids']: trail+='; исключить после '+', '.join(c['forbids'])
        out.append(f'- {c["label"]}{trail}')
(OUT/'Seventh_Board_Novel.md').write_text('\n'.join(out)+'\n',encoding='utf-8')
