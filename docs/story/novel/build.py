"""Build and exhaustively validate the offline gamebook. Python 3.10+."""
from pathlib import Path
from functools import lru_cache
import json, re, html
from collections import Counter
ROOT=Path(__file__).parent
OUT=ROOT/'dist'
OUT.mkdir(exist_ok=True)
SCENES={}
pattern=re.compile(r'^(\d{3})(?:\?(\d{3}):(\d{3}))?(?:@(\d{3}(?:,\d{3})*))?(?:!(\d{3}(?:,\d{3})*))?(?:#(in|out))?$')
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
                dest,condition,alt,req,forbid,place=m.groups()
                choices.append(dict(to=dest,label=label,ifVisited=condition,otherwise=alt,requires=req.split(',') if req else [],forbids=forbid.split(',') if forbid else [],place=place))
            else: body.append(line)
        SCENES[sid]={'title':title,'text':'\n'.join(body).strip(),'choices':choices,'source':f.name}
assert set(SCENES)=={f'{i:03d}' for i in range(1,len(SCENES)+1)}
# Context prose is authored, not generated. Every conditional fragment is keyed to the history.
history_inserts=json.loads((ROOT/'history_inserts.json').read_text())
sport_reactions=json.loads((ROOT/'sport_reactions.json').read_text())
for sid,items in history_inserts.items():
    assert sid in SCENES,sid
    for item in items:
        assert item['position'] in ('before','after'),item
        assert item['text'].strip(),item
    SCENES[sid]['historyInserts']=items
for sid,items in sport_reactions.items():
    assert sid in SCENES,sid
    assert len({item['person'] for item in items})==len(items)
    for item in items: assert item['invited'] and item['notInvited'],item
    SCENES[sid]['sportReactions']=items
# Conditions of an insert: requires (all), any (at least one), forbids (none), npc (simulated game), cup (final list of invitations; won/lost in the last round; lot/noLot: whether a draw decided the place; champ: the only winners; share: number of pairs sharing the first place; mine: own points after two rounds).
NPC={'rin_kei':('Рин','Кэй'),'yuki_rin':('Юки','Рин'),'aya_mori':('Ая','Мори')}
def when(x):
    out=[]
    if x.get('requires'): out.append('если пройдены '+', '.join(x['requires']))
    if x.get('any'): out.append('если пройдена одна из '+', '.join(x['any']))
    if x.get('forbids'): out.append('если не пройдены '+', '.join(x['forbids']))
    if x.get('npc'): out.append('если партию '+' – '.join(NPC[x['npc']['match']])+' выиграл(а) '+x['npc']['winner'])
    c=x.get('cup',{})
    if c.get('in'): out.append('в четвёрке: '+', '.join(c['in']))
    if c.get('out'): out.append('вне четвёрки: '+', '.join(c['out']))
    if c.get('won'): out.append('последний тур выиграли: '+', '.join(c['won']))
    if c.get('lost'): out.append('последний тур проиграли: '+', '.join(c['lost']))
    if c.get('draw'): out.append({'none':'жребий не понадобился','one':'три пары тянули жребий на одно место','two':'три пары тянули жребий на два места'}[c['draw']])
    if 'mine' in c: out.append(f"очков у своей пары после двух туров: {c['mine']}")
    if c.get('champ'): out.append('кубок выиграли без дележа: '+', '.join(c['champ']))
    if c.get('share'): out.append(f"первое место разделили пары: {c['share']}")
    if c.get('lot'): out.append('место решал жребий: '+', '.join(c['lot']))
    if c.get('noLot'): out.append('место решили очки: '+', '.join(c['noLot']))
    return '; '.join(out)
def item_flags(x): return set(x.get('requires',[]))|set(x.get('forbids',[]))|set(x.get('any',[]))
def words(s): return len(re.findall(r'\b[\w-]+\b',s['text']))
GRAPH=set()
for sid,s in SCENES.items():
    if not s['choices']: assert '[КОНЕЦ' in s['text'],sid
    places={c['place'] for c in s['choices']}
    assert places=={None} or not places or places=={'in','out'},(sid,'place options must cover both cases')
    for x in s.get('historyInserts',[]):
        assert item_flags(x)<=SCENES.keys(),(sid,x)
        assert set(x.get('cup',{}))<={'in','out','won','lost','lot','noLot','draw','mine','champ','share'},x
        if x.get('npc'): assert x['npc']['winner'] in NPC[x['npc']['match']],x
        x['when']=when(x)
    for c in s['choices']:
        GRAPH.update(f for f in [c['ifVisited'],*c['requires'],*c['forbids']] if f)
        for dest in [c['to'],c['otherwise']]:
            if dest: assert dest in SCENES,(sid,dest)
assert GRAPH<=SCENES.keys()
def available(sid,seen):
    for c in SCENES[sid]['choices']:
        if all(x in seen for x in c['requires']) and not any(x in seen for x in c['forbids']):
            yield c['otherwise'] if c['ifVisited'] and c['ifVisited'] not in seen else c['to']
def explore(flags):
    """All reachable (scene, relevant history) states. Small flag sets keep this exhaustive."""
    flags=frozenset(flags)
    start=('001',frozenset({'001'})&flags);stack=[start];states={start};edges={}
    while stack:
        state=stack.pop();sid,seen=state
        nxt=[(d,seen|({d}&flags)) for d in available(sid,seen)]
        assert len({d for d,_ in nxt})==len(nxt) or any(c['place'] for c in SCENES[sid]['choices']),(sid,'duplicate destination')
        if not nxt: assert not SCENES[sid]['choices'],f'deadend {sid}'
        edges[state]=nxt
        for n in nxt:
            if n not in states: states.add(n);stack.append(n)
    return states,edges,start
SCHOOL={'163','164','165'}
states,edges,start=explore(GRAPH|SCHOOL)
reached={s for s,_ in states};assert reached==SCENES.keys(),sorted(SCENES.keys()-reached)
ends=set();memo={}
import sys;sys.setrecursionlimit(10000)
active=set()
def walk(state):
    if state in memo: return memo[state]
    assert state not in active,('cycle',state);active.add(state)
    sid,seen=state;w=words(SCENES[sid]);kids=list(dict.fromkeys(edges[state]))
    if not kids:
        assert seen&SCHOOL,f'no school resolution {sid}';ends.add(sid);r=(1,1,1,w,w)
    else:
        c=[walk(k) for k in kids]
        r=(sum(x[0] for x in c),1+min(x[1] for x in c),1+max(x[2] for x in c),w+min(x[3] for x in c),w+max(x[4] for x in c))
    active.discard(state);memo[state]=r
    return r
paths,short,long,minwords,maxwords=walk(start)
reached_inserts=0
cache={}
for sid,s in SCENES.items():
    for x in s.get('historyInserts',[]):
        key=frozenset(item_flags(x))
        if key not in cache: cache[key]=explore(GRAPH|key)[0]
        ok=any(q==sid and all(f in seen or f==sid for f in x.get('requires',[])) and not any(f in seen for f in x.get('forbids',[])) and (not x.get('any') or any(f in seen for f in x['any'])) for q,seen in cache[key])
        assert ok,('unreachable prose insert',sid,x['when'],x['text'][:60]);reached_inserts+=1
inserts=[x for s in SCENES.values() for x in s.get('historyInserts',[])]
stats=dict(scenes=len(SCENES),words=sum(map(words,SCENES.values())),contextWords=sum(words(x) for x in inserts),sportVariantWords=sum(words({'text':x['invited']})+words({'text':x['notInvited']}) for items in sport_reactions.values() for x in items),contextVariants=reached_inserts,terminalScenes=sorted(ends),pathCount=paths,minScenes=short,maxScenes=long,minWords=minwords,maxWords=maxwords,states=len(states))
print(json.dumps(stats,ensure_ascii=False,indent=2))
variants=json.loads((ROOT/'epilogue_variants.json').read_text())
groups={'rin':['040','118'],'nana':['060','121'],'mio':['080','119'],'aya':['100','120'],'yuki':['139','140'],'go':['112']}
for group,ids in groups.items():
    for sid in ids: SCENES[sid]['variants']=variants[group]
data={'title':'Пока не убраны камни','version':'2.6-draft','start':'001','scenes':SCENES,'glossary':json.loads((ROOT/'glossary.json').read_text(encoding='utf-8')),'stats':stats}
(OUT/'Seventh_Board_Novel.json').write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
(OUT/'validation.json').write_text(json.dumps(stats,ensure_ascii=False,indent=2)+'\n')
# No external assets, no network access and no AI; local state is only reading history.
template=(ROOT/'reader_template.html').read_text(encoding='utf-8')
payload=json.dumps(data,ensure_ascii=False,separators=(',',':')).replace('</','<\\/')
(OUT/'Seventh_Board_Novel.html').write_text(template.replace('/*__NOVEL_DATA__*/',payload),encoding='utf-8')
# Manuscript as markdown with visible conditions for review.
out=['# Пока не убраны камни\n','Полная интерактивная рукопись. Для прохождения откройте автономный HTML.\n']
for sid,s in SCENES.items():
    out.extend([f'\n## {sid}. {s["title"]}\n',s['text']+'\n'])
    for condition,variant in s.get('variants',{}).items():
        out.append(f'\nВставка после {condition}: {variant}\n')
    for item in s.get('historyInserts',[]):
        out.append(f"\nВставка ({item['position']}; {item['when']}): {item['text']}\n")
    for item in s.get('sportReactions',[]):
        out.append(f"\nРеакция ({item['person']} в списке четырёх первых приглашений): {item['invited']}\n")
        out.append(f"\nРеакция ({item['person']} вне первого списка): {item['notInvited']}\n")
    for c in s['choices']:
        trail=f' → {c["to"]}'
        if c['ifVisited']: trail+=f' (если пройдена {c["ifVisited"]}; иначе {c["otherwise"]})'
        if c['requires']: trail+='; только после '+', '.join(c['requires'])
        if c['forbids']: trail+='; исключить после '+', '.join(c['forbids'])
        if c['place']: trail+='; если вы в списке четырёх' if c['place']=='in' else '; если вас нет в списке'
        out.append(f'- {c["label"]}{trail}')
out.append('\n## Словарик\n')
for term,meaning in data['glossary']: out.append(f'- **{term}**: {meaning}')
(OUT/'Seventh_Board_Novel.md').write_text('\n'.join(out)+'\n',encoding='utf-8')
