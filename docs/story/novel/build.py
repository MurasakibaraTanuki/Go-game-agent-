"""Build and exhaustively validate the offline gamebook. Python 3.10+."""
from pathlib import Path
from functools import lru_cache
import json, re, html
from collections import Counter
import beats as BEATS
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
        choices=[];body=[];stage=[]
        for line in lines:
            if line.startswith('& '): stage.append(line[2:].strip());continue # for the artist, never shown to the reader
            if line.startswith('-> '):
                rule,label,*need=line[3:].split(' | ')
                m=pattern.fullmatch(rule)
                if not m: raise ValueError((sid,line))
                dest,condition,alt,req,forbid,place=m.groups()
                choices.append(dict(to=dest,label=label,ifVisited=condition,otherwise=alt,requires=req.split(',') if req else [],forbids=forbid.split(',') if forbid else [],place=place,**({'when':BEATS.condition(need[0],sid)} if need else {})))
            else: body.append(line)
        text,beats,show,when_=BEATS.parse(sid,'\n'.join(body).strip())
        SCENES[sid]={'title':title,'text':text,'choices':choices,'source':f.name}
        if show: SCENES[sid]['show']=show
        if beats is not None: SCENES[sid]['beats']=beats
        if when_: SCENES[sid]['when']=when_
        if stage: SCENES[sid]['stage']=' '.join(stage)
assert set(SCENES)=={f'{i:03d}' for i in range(1,len(SCENES)+1)}
HERE='[тут]' # a paragraph of its own: inserts with position "here" go in this place
# Short versions of common scenes for a reader who has read the full text in an earlier playthrough.
for chunk in re.split(r'^@@ ',(ROOT/'again.txt').read_text(encoding='utf-8'),flags=re.M)[1:]:
    head,text=chunk.split('\n',1);sid,*rest=head.strip().split(' | ')
    if 'beats' in SCENES[sid]: continue # the decisions of a scene are never skipped
    text=re.split(r'^# ',text,flags=re.M)[0].strip()
    if not rest: SCENES[sid]['again']=text;continue
    who,after=rest;after=after.split();assert set(after)<=SCENES.keys(),head
    SCENES[sid].setdefault('eyes',[]).append(dict(who=who,after=after,text=text))
# Context prose is authored, not generated. Every conditional fragment is keyed to the history.
history_inserts=json.loads((ROOT/'history_inserts.json').read_text())
sport_reactions=json.loads((ROOT/'sport_reactions.json').read_text())
for sid,items in history_inserts.items():
    assert sid in SCENES,sid
    for item in items:
        assert item['position'] in ('before','after','here'),item
        assert item['text'].strip(),item
        if 'if' in item: item['marks']=BEATS.condition(item.pop('if'),sid)
    SCENES[sid]['historyInserts']=items
    assert SCENES[sid]['text'].count(HERE)==(1 if any(x['position']=='here' for x in items) else 0),(sid,'the marker and the inserts for it')
for sid,items in sport_reactions.items():
    assert sid in SCENES,sid
    assert len({item['person'] for item in items})==len(items)
    for item in items: assert item['invited'] and item['notInvited'],item
    SCENES[sid]['sportReactions']=items
# Optional games between scenes (play_club.txt), the go fair (play_fair.txt) and the small problems.
def blocks(name):
    """Sections start with "= key" or "@@ id | ..."; lines with # at the top are comments."""
    head=None;out=[]
    for line in (ROOT/name).read_text(encoding='utf-8').splitlines():
        if line.startswith('#') and head is None: continue
        m=re.match(r'(=|@@) (.+)$',line)
        if m: head=[m[1],m[2],[]];out.append(head)
        elif head: head[2].append(line)
    return [(a,b,'\n'.join(c).strip()) for a,b,c in out]
def lines(s): return [x for x in s.splitlines() if x.strip()]
def person(head,body):
    pid,kind,labels,rank,code=head.split(' | ')
    p=dict(id=pid,kind=kind,labels=labels.split('; '),rank=rank,kata=code,where=[],texts={})
    where,_,rest=('\n'+body).partition('\n[')
    for part in where.replace('where:','').strip().split(';' if kind=='guest' else ','):
        part=part.strip()
        if not part: continue
        if kind=='guest': a,b=part.split('-');p['where'].append([int(a),int(b)])
        else: e,_,f=part.partition('!');p['where'].append({'evening':int(e),'forbids':f.split() if f else []})
    for chunk in re.split(r'^\[',rest and '['+rest,flags=re.M)[1:]:
        tag,text=chunk.split(']',1);p['texts'].setdefault(tag,[]).append(text.strip())
    keys=['win+','win','loss','loss+','resign','stop'] if kind=='member' else ['win','loss','stop']
    for k in keys: assert len(p['texts'][k])==1,(pid,k)
    assert re.fullmatch(r'\d+[kd]',code),pid
    return p
CLUB=dict(hero='2k',evenings=[],people=[],before=[],after=[],afterAny=[],afterResign=[],afterStop=[],right=[],wrong=[])
for mark,head,body in blocks('play_club.txt'):
    if mark=='@@': CLUB['people'].append(person(head,body))
    elif head=='evenings':
        for line in lines(body):
            m=re.fullmatch(r'(\d+): ([\d ]+|end) \| (.+)',line);ids=[] if m[2]=='end' else m[2].split()
            assert set(ids)<=SCENES.keys(),line
            CLUB['evenings'].append(dict(week=int(m[1]),scenes=ids,end=m[2]=='end',text=m[3]))
    else: CLUB[{'repeat before':'before','repeat after':'after','repeat any':'afterAny','repeat resign':'afterResign','repeat stop':'afterStop','problem right':'right','problem wrong':'wrong'}[head]]=lines(body)
WEEKS={e['week'] for e in CLUB['evenings']}
for p in CLUB['people']:
    if p['kind']=='guest': assert len(p['labels'])==len(p['where'])==len(p['texts']['before'])==len(p['texts']['talk'])==2,p['id']
    else:
        assert {w['evening'] for w in p['where']}<=WEEKS and len(p['texts']['before'])==3,p['id']
        assert {f for w in p['where'] for f in w['forbids']}<=SCENES.keys(),p['id']
FAIR=dict(intro='',people=[],gifts=[],companions={})
for mark,head,body in blocks('play_fair.txt'):
    if head=='intro': FAIR['intro']=body
    elif mark=='=':
        k,sid=head.split();FAIR['companions'].setdefault(sid,{})[k]=lines(body)
    elif head=='gifts':
        for line in lines(body):
            gid,cost,name=line.split(' | ');FAIR['gifts'].append(dict(id=gid,cost=int(cost),name=name,art=(ROOT/'art'/(gid+'.svg')).read_text(encoding='utf-8').strip()))
    elif head.startswith('to '):
        sid,who,dative=head[3:].split(' | ');c=FAIR['companions'][sid];c['name']=who;c['to']=dative
        c['gifts']={m[1]:m[2].strip() for m in re.finditer(r'^([a-z]+) \| (.*?)(?=^[a-z]+ \| |\Z)',body,flags=re.M|re.S)}
        assert set(c['gifts'])=={g['id'] for g in FAIR['gifts']},sid
    else: FAIR['people'].append(person(head,body))
assert set(FAIR['companions'])<=SCENES.keys()
import sys;sys.path.insert(0,str(ROOT/'problems'))
import solver
PROBLEMS=[]
for p in json.loads((ROOT/'problems/problems.json').read_text(encoding='utf-8')):
    board,good,bad=solver.check(p)
    PROBLEMS.append(dict(id=p['id'],place=p['place'],task=p['task'],solved=p['solved'],board=board,answer=good,replies={str(a):q for a,q in bad.items()},marks=list(solver.parse(p['rows'])[2]) if p.get('mark') else []))
# The membership form of scene 236: the reader's name, rank, style and a bird instead of a photo.
CARD=json.loads((ROOT/'card.json').read_text(encoding='utf-8'))
GAMES=json.loads((ROOT/'story_games.json').read_text(encoding='utf-8'))
# Every game of the story continues after a win and after a loss, and nothing else leaves its scene.
for sid,g in GAMES.items():
    assert g['win'] and g['loss'] and sorted(g['win']+g['loss'])==sorted(c['to'] for c in SCENES[sid]['choices']),('game outcomes',sid)
assert CARD['scene'] in SCENES and set(CARD['reasons'])<=SCENES.keys()
CARD['birds']=[dict(id=k,name=n,art=(ROOT/'art'/f'bird_{k}.svg').read_text(encoding='utf-8').strip()) for k,n in CARD['birds']]
BANDS={'none':'сила не указана','weak':'20–10 кю','middle':'9–2 кю','strong':'1 кю и сильнее'}
def plain(t):
    """Print version of [[text without a name|text with the name]] and of the placeholders."""
    return re.sub(r'\[\[(.*?)\|(.*?)\]\]',r'\1',t).replace('{name}','(имя)').replace('{rank}','(сила)').replace('{four}','(итоговый состав)')
# Conditions of an insert: requires (all), any (at least one), forbids (none), npc (simulated game), cup (in/out: first list of invitations; seat/noSeat: who really studies there after the refusals; won/lost in the last round; lot/noLot: whether a draw decided the place; champ: the only winners; share: number of pairs sharing the first place; mine: own points after two rounds; hope: with no points after two rounds, whether a win can still lead to a draw for the second place; total: own points after three rounds).
NPC={'rin_kei':('Рин','Кэй'),'yuki_rin':('Юки','Рин'),'aya_mori':('Ая','Мори')}
def when(x):
    out=[]
    if x.get('requires'): out.append('если пройдены '+', '.join(x['requires']))
    if x.get('any'): out.append('если пройдена одна из '+', '.join(x['any']))
    if x.get('forbids'): out.append('если не пройдены '+', '.join(x['forbids']))
    if x.get('npc'): out.append('если партию '+' – '.join(NPC[x['npc']['match']])+' выиграл(а) '+x['npc']['winner'])
    c=x.get('cup',{})
    if c.get('seat'): out.append('занимается в закрытой группе: '+', '.join(c['seat']))
    if c.get('noSeat'): out.append('в закрытую группу в итоге не попал(а): '+', '.join(c['noSeat']))
    if c.get('in'): out.append('в четвёрке: '+', '.join(c['in']))
    if c.get('out'): out.append('вне четвёрки: '+', '.join(c['out']))
    if c.get('won'): out.append('последний тур выиграли: '+', '.join(c['won']))
    if c.get('lost'): out.append('последний тур проиграли: '+', '.join(c['lost']))
    if c.get('draw'): out.append({'none':'жребий не понадобился','one':'три пары тянули жребий на одно место','two':'три пары тянули жребий на два места'}[c['draw']])
    if 'mine' in c: out.append(f"очков у своей пары после двух туров: {c['mine']}")
    if 'hope' in c: out.append('победа в третьем туре ещё даёт шанс на жребий' if c['hope'] else 'в первую четвёрку уже не попасть')
    if 'total' in c: out.append('очков у своей пары после трёх туров: '+' или '.join(map(str,c['total'])))
    if c.get('champ'): out.append('кубок выиграли без дележа: '+', '.join(c['champ']))
    if c.get('share'): out.append(f"первое место разделили пары: {c['share']}")
    if c.get('lot'): out.append('место решал жребий: '+', '.join(c['lot']))
    if c.get('noLot'): out.append('место решили очки: '+', '.join(c['noLot']))
    k=x.get('club',{})
    for who,n in k.items(): out.append((f"сыграно тренировочных партий: {n} или больше" if who=='total' else 'есть тренировочная партия с соперником «'+next(p for p in CLUB['people'] if p['id']==who)['labels'][0]+'»'))
    k=x.get('card',{})
    if 'name' in k: out.append('если в анкете '+('указано' if k['name'] else 'не указано')+' имя')
    if 'band' in k: out.append('если в анкете '+BANDS[k['band']])
    if 'style' in k: out.append('если стиль в анкете: '+dict(CARD['styles'])[k['style']].lower())
    if x.get('marks'): out.append(BEATS.words_of(x['marks']))
    if x.get('gift'): out.append('если на ярмарке вы сделали подарок')
    return '; '.join(out)
# Who speaks. A paragraph `@Рин: «...»` or `@Рин (Девушка): «...»` (a label until the name is known) is a line of that person;
# the mark leaves the text and goes to `voices`: {number of the paragraph: [person, label]}. In the game this is the name plate.
CAST={'Я','Рин','Нана','Мио','Ая','Юки','Кэй','Сота','Дзюн','Мори','Начальник','Хозяин','Смотритель','Мидори','Фудзита','Парень','Отец','Ито','Хара','Окада','Мальчик','Старик','Мама','Соседка','Судзуки','Тору','Канэда','Исида','Танабэ','Все','Врач','Медсестра','Мидзуно','Мать','Девочка','Мацуи','Диспетчер','Старушка','Кита','Аоки','Сакаки','Кудо','Мики'}
SPEECH=re.compile(r'@([А-ЯЁ][а-яё]*)(?: \((.+?)\))?: («.+»\.?)')
def take_speakers(d,where,key='text',who='voices'):
    parts=re.split(r'\n\n+',d[key]);found={}
    for i,p in enumerate(parts):
        if not p.startswith('@'): continue
        m=SPEECH.fullmatch(p);assert m and m[1] in CAST,(where,p)
        parts[i]=m[3];found[str(i)]=[m[1],m[2] or m[1]]
    if not found: return
    d[key]='\n\n'.join(parts);d[who]=found
    for i,p in enumerate(parts):
        assert str(i) in found or not p.startswith('«'),(where,'a line without a speaker',p)
        assert len(p)<=270,(where,'too long for one box on the screen',len(p),p)
for sid,s in SCENES.items():
    take_speakers(s,sid)
    for b in s.get('beats',[]):
        for o in b.get('options',[b]): take_speakers(o,(sid,b['kind']))
    if s.get('show'): BEATS.check_screen(sid,s)
    if 'again' in s: take_speakers(s,sid+' again',key='again',who='againVoices')
    for x in s.get('eyes',[])+s.get('historyInserts',[]): take_speakers(x,sid)
    if s.get('show'): BEATS.stage_inserts(s)
    for x in s.get('sportReactions',[]):
        for key in ('invited','notInvited'): take_speakers(x,sid+' sport',key=key,who=key+'Voices')
def marked(text,who,form='{}: {}'):
    return '\n\n'.join(form.format((who or {})[str(i)][1],p) if str(i) in (who or {}) else p for i,p in enumerate(re.split(r'\n\n+',text)))
def item_flags(x): return set(x.get('requires',[]))|set(x.get('forbids',[]))|set(x.get('any',[]))
def words(s):
    # Of several answers the reader sees one, so a decision counts as its longest answer.
    return len(re.findall(r'\b[\w-]+\b',s['text'].replace(HERE,'')))+sum(max(words(o) for o in b.get('options',[b])) for b in s.get('beats',[]))
for sid,s in SCENES.items(): assert HERE not in s['text'] or f'\n\n{HERE}\n\n' in '\n\n'+s['text']+'\n\n' and 'again' not in s,sid
assert all(words({'text':s['again']})<words(s)*.75 for s in SCENES.values() if 'again' in s)
for sid,s in SCENES.items():
    for x in s.get('eyes',[]): assert 'again' in s and words(x)<words(s),(sid,x['who'],words(x),words(s))
GRAPH=set()
for sid,s in SCENES.items():
    if not s['choices']: assert '[КОНЕЦ' in s['text'],sid
    places={c['place'] for c in s['choices']}
    assert places=={None} or not places or places=={'in','out'},(sid,'place options must cover both cases')
    for x in s.get('historyInserts',[]):
        assert item_flags(x)<=SCENES.keys(),(sid,x)
        assert set(x.get('cup',{}))<={'in','out','seat','noSeat','won','lost','lot','noLot','draw','mine','hope','total','champ','share'},x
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
NEXT={sid:{d for c in s['choices'] for d in (c['to'],c['otherwise']) if d} for sid,s in SCENES.items()}
def reach(sid):
    out={sid};stack=[sid]
    while stack:
        for d in NEXT[stack.pop()]-out: out.add(d);stack.append(d)
    return out
REACH={sid:reach(sid) for sid in SCENES}
# A choice with a condition on a decision or a relationship is a bonus: somewhere to go must remain without it.
MARKS={}
for sid,s in SCENES.items():
    for b in s.get('beats',[]):
        for o in b.get('options',[]):
            if 'mark' in o: MARKS.setdefault(o['mark'],set()).add(sid)
ASKED={}
for sid,s in SCENES.items():
    for c in [b['when'] for b in s.get('beats',[]) if 'when' in b]+[o['when'] for b in s.get('beats',[]) for o in b.get('options',[]) if 'when' in o]+[c['when'] for c in s['choices'] if 'when' in c]+[x['marks'] for x in s.get('historyInserts',[]) if 'marks' in x]:
        for f in BEATS.flags(c):
            if f.isdigit(): assert f in SCENES,(sid,f);continue
            assert f in MARKS,(sid,'nobody sets the mark',f);ASKED.setdefault(f,set()).add(sid)
            assert any(sid in REACH[a] for a in MARKS[f]),(sid,'the mark is set too late',f)
USED={sid:{f for c in s['choices'] for f in [c['ifVisited'],*c['requires'],*c['forbids']] if f} for sid,s in SCENES.items()}
LIVE={sid:frozenset(f for d in REACH[sid] for f in USED[sid if d==sid else d]) for sid in SCENES}
def every_answer_leads(sid):
    """One question of the scene is always asked and each of its answers opens a way out of its own."""
    ways=[c['when'] for c in SCENES[sid]['choices'] if 'when' in c and not c['requires'] and not c['forbids']]
    return any('when' not in b and b.get('options') and all('mark' in o and BEATS.condition(o['mark'],sid) in ways for o in b['options']) for b in SCENES[sid].get('beats',[]))
def explore(keep=(),targets=None):
    """All reachable (scene, relevant history) states. A visited scene is remembered only while a later choice
    can ask for it; the scenes in keep are remembered up to the targets (to the very end without targets)."""
    keep=frozenset(keep)
    live={sid:LIVE[sid]|(keep if targets is None or REACH[sid]&targets else frozenset()) for sid in SCENES}
    start=('001',frozenset({'001'})&live['001']);stack=[start];states={start};edges={}
    while stack:
        state=stack.pop();sid,seen=state
        nxt=[(d,(seen|{d})&live[d]) for d in available(sid,seen)]
        assert not SCENES[sid]['choices'] or every_answer_leads(sid) or any('when' not in c and all(x in seen for x in c['requires']) and not any(x in seen for x in c['forbids']) for c in SCENES[sid]['choices']),(sid,'only conditional ways out')
        assert len({d for d,_ in nxt})==len(nxt) or any(c['place'] for c in SCENES[sid]['choices']),(sid,'duplicate destination')
        if not nxt: assert not SCENES[sid]['choices'],f'deadend {sid}'
        edges[state]=nxt
        for n in nxt:
            if n not in states: states.add(n);stack.append(n)
    return states,edges,start
SCHOOL={'163','164','165'}
states,edges,start=explore(SCHOOL)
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
by_key={}
for sid,s in SCENES.items():
    for x in s.get('historyInserts',[]): by_key.setdefault(frozenset(item_flags(x)),[]).append((sid,x))
for key,items in by_key.items():
    found={}
    for q,seen in explore(key,{sid for sid,_ in items})[0]: found.setdefault(q,set()).add(seen&key)
    for sid,x in items:
        ok=any(all(f in seen or f==sid for f in x.get('requires',[])) and not any(f in seen for f in x.get('forbids',[])) and (not x.get('any') or any(f in seen for f in x['any'])) for seen in found.get(sid,()))
        assert ok,('unreachable prose insert',sid,x['when'],x['text'][:60]);reached_inserts+=1
inserts=[x for s in SCENES.values() for x in s.get('historyInserts',[])]
playText=json.dumps([[p['texts'],p['labels']] for p in CLUB['people']+FAIR['people']]+[c['gifts'] for c in FAIR['companions'].values()],ensure_ascii=False)
stats=dict(scenes=len(SCENES),words=sum(map(words,SCENES.values())),contextWords=sum(words(x) for x in inserts),sportVariantWords=sum(words({'text':x['invited']})+words({'text':x['notInvited']}) for items in sport_reactions.values() for x in items),contextVariants=reached_inserts,shortVersions=sum('again' in s for s in SCENES.values()),otherEyes=sum(len(s.get('eyes',[])) for s in SCENES.values()),playWords=words({'text':playText.replace('\\n',' ')}),opponents=len(CLUB['people'])+len(FAIR['people']),problems=len(PROBLEMS),terminalScenes=sorted(ends),pathCount=paths,minScenes=short,maxScenes=long,minWords=minwords,maxWords=maxwords,states=len(states))
print(json.dumps(stats,ensure_ascii=False,indent=2))
variants=json.loads((ROOT/'epilogue_variants.json').read_text())
groups={'rin':['040','118'],'nana':['060','121'],'mio':['080','119'],'aya':['100','120'],'yuki':['139','140'],'go':['112']}
for group,ids in groups.items():
    voices={}
    for outcome in variants[group]:
        d=variants[group];keep=dict(text=d[outcome]);take_speakers(keep,(group,outcome));d[outcome]=keep['text']
        if 'voices' in keep: voices[outcome]=keep['voices']
    for sid in ids: SCENES[sid]['variants'],SCENES[sid]['variantVoices']=variants[group],voices
data={'title':'Пока не убраны камни','version':'3.0','start':'001','scenes':SCENES,'glossary':json.loads((ROOT/'glossary.json').read_text(encoding='utf-8')),'card':CARD,'club':CLUB,'fair':FAIR,'games':GAMES,'problems':PROBLEMS,'stats':stats}
(OUT/'Seventh_Board_Novel.json').write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
(OUT/'validation.json').write_text(json.dumps(stats,ensure_ascii=False,indent=2)+'\n')
(OUT/'Staging.ru.md').write_text(BEATS.table(SCENES),encoding='utf-8');(OUT/'Relations.ru.md').write_text(BEATS.relations(SCENES),encoding='utf-8');(ROOT/'art/SCENES.ru.md').write_text(BEATS.drawings(SCENES),encoding='utf-8');(ROOT/'art/ARTIST.ru.md').write_text(BEATS.artist(SCENES),encoding='utf-8')
needed=BEATS.missing(SCENES);listed=(ROOT/'art/TO_DRAW.ru.md').read_text(encoding='utf-8')
assert all(f'`{n}.' in listed for n in needed if not n.startswith('cg-')),('not in the list for the artist',[n for n in needed if f'`{n}.' not in listed and not n.startswith('cg-')])
print('drawings to make for the new scenes:',len(needed))
# No external assets, no network access and no AI; local state is only reading history.
template=(ROOT/'reader_template.html').read_text(encoding='utf-8')
payload=json.dumps({**data,'scenes':{k:{a:b for a,b in s.items() if a!='stage'} for k,s in SCENES.items()}},ensure_ascii=False,separators=(',',':')).replace('</','<\\/')
(OUT/'Seventh_Board_Novel.html').write_text(template.replace('/*__NOVEL_DATA__*/',payload),encoding='utf-8')
# Manuscript as markdown with visible conditions for review.
out=['# Пока не убраны камни\n','Полная интерактивная рукопись. Для прохождения откройте автономный HTML.\n']
for sid,s in SCENES.items():
    M='**{}:** {}'
    here='\n\n'.join(f"Вставка ({x['when']}): {marked(x['text'],x.get('voices'),M)}" for x in s.get('historyInserts',[]) if x['position']=='here')
    out.extend([f'\n## {sid}. {s["title"]}\n',('*Для художника: '+s['stage']+'*\n\n' if 'stage' in s else '')+plain(BEATS.manuscript(s,lambda a,b:marked(a,b,M)).replace(HERE,here))+'\n'])
    if 'again' in s: out.append('\nКороткая версия для повторного чтения:\n\n'+marked(s['again'],s.get('againVoices'),M)+'\n')
    for x in s.get('eyes',[]): out.append(f"\nГлазами {x['who']} (если раньше прочитана одна из сцен {', '.join(x['after'])}):\n\n{marked(x['text'],x.get('voices'),M)}\n")
    for condition,variant in s.get('variants',{}).items():
        out.append(f'\nВставка после {condition}: {marked(variant,s['variantVoices'].get(condition),M)}\n')
    for item in s.get('historyInserts',[]):
        if item['position']!='here': out.append(f"\nВставка ({item['position']}; {item['when']}): {plain(marked(item['text'],item.get('voices'),M))}\n")
    for item in s.get('sportReactions',[]):
        out.append(f"\nРеакция ({item['person']} в списке четырёх первых приглашений): {item['invited']}\n")
        out.append(f"\nРеакция ({item['person']} вне первого списка): {item['notInvited']}\n")
    for c in s['choices']:
        trail=f' → {c["to"]}'
        if c['ifVisited']: trail+=f' (если пройдена {c["ifVisited"]}; иначе {c["otherwise"]})'
        if c['requires']: trail+='; только после '+', '.join(c['requires'])
        if c['forbids']: trail+='; исключить после '+', '.join(c['forbids'])
        if 'when' in c: trail+='; только если '+BEATS.words_of(c['when'])
        if c['place']: trail+='; если вы в списке четырёх' if c['place']=='in' else '; если вас нет в списке'
        out.append(f'- {c["label"]}{trail}')
TAGS={'about':'Кто это (строка под именем)','before':'Перед партией','win+':'Победа с запасом','win':'Победа','loss':'Поражение','loss+':'Поражение с большим отставанием','resign':'Сдача или просрочка','stop':'Партия прервана','talk':'Разговор после партии'}
def opponent(p):
    where='; '.join(f"визит {i+1}: четверги {a}–{b}" for i,(a,b) in enumerate(p['where'])) if p['kind']=='guest' else ', '.join(str(w['evening'])+(' (не после '+', '.join(w['forbids'])+')' if w['forbids'] else '') for w in p['where'])
    out.append(f"\n### {' → '.join(p['labels'])} · {p['rank']}\n")
    if where: out.append(f"Когда доступен: {where}. 13 означает время после финала.\n")
    for k,v in p['texts'].items():
        for i,t in enumerate(v): out.append(f"**{TAGS[k]}{' '+str(i+1) if len(v)>1 else ''}.** {t}\n")
out.append('\n## Тренировки в клубе\n')
for e in CLUB['evenings']: out.append(f"- {'После финала' if e['end'] else 'Четверг '+str(e['week'])+', сцены '+', '.join(e['scenes'])}: {e['text']}")
for p in CLUB['people']: opponent(p)
out.append('\n## Ярмарка го\n\n'+FAIR['intro']+'\n')
for p in FAIR['people']: opponent(p)
out.append('\n### Призы\n')
for g in FAIR['gifts']: out.append(f"- {g['name']}, жетонов: {g['cost']} ([рисунок](../art/{g['id']}.svg))")
for sid,c in FAIR['companions'].items():
    out.append(f"\n### {c['name']}, сцена {sid}\n")
    out.append('Задача решена: '+' / '.join(c['right'])+'\n');out.append('Ошибка: '+' / '.join(c['wrong'])+'\n')
    for g in FAIR['gifts']: out.append(f"**{g['name']}.** {c['gifts'][g['id']]}\n")
out.append('\n## Задачи\n')
for p in PROBLEMS:
    out.append(f"\n**{p['task']}** ({'клуб' if p['place']=='club' else 'ярмарка'}, ход чёрных)\n\n```\n"+'\n'.join(' '.join(p['board'][y*9:y*9+9]).replace('B','X').replace('W','O') for y in range(9))+f"\n```\n\nОтвет: {solver.nm(p['answer'])}, считая от левого верхнего угла. {p['solved']}")
out.append('\n## Словарик\n')
for term,meaning in data['glossary']: out.append(f'- **{term}**: {meaning}')
(OUT/'Seventh_Board_Novel.md').write_text('\n'.join(out)+'\n',encoding='utf-8')
