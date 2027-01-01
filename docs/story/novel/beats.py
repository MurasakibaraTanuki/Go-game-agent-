"""Decisions inside a scene, their echoes and what is on the screen. Used by build.py; the syntax is in TECH.ru.md.

Paragraphs are separated by a blank line. A line of its own:
    ^ Первый четверг октября · вечер · дождь            when it happens, shown before the scene
    ! school_rain | sota | rin ; note                   background | who stands on the left | on the right
    ! = | nana                                          the same background, Nana alone in the middle
    ! train | *                                         a phone: whoever writes is shown in a small window
    ?? Нана смотрит на вас. | 8 | 3                     a decision: the question | seconds | option if the time is out
    + Кивнуть | Нана +2; Сота -1 | nod | Нана это запомнит | Вы кивнули Нане
                                                        label | score | mark | quiet note | line for the last page
    ??                                                  the end of the decision
    =? Сота | 3 кю | 9                                  a real game: opponent | rank | board; options: win, then loss
    ?? [nod] Что сказать?                               a condition of a decision; the same before a label after +
    [тут]                                               a paragraph of its own: inserts with position "here" from history_inserts.json
    %% nod; Нана>=3; !014                               the text up to the next %% is shown only then
"""
import json,re,sys
sys.setrecursionlimit(5000)
from pathlib import Path
ROOT=Path(__file__).parent
PEOPLE=['Рин','Нана','Мио','Ая','Юки','Кэй','Сота','Дзюн','Мори']
ART=json.loads((ROOT/'art/drawings.json').read_text(encoding='utf-8'))
BG=set(ART['bg']);FIG=set(ART['figures']);TODO=ART['todo']
assert not [n for n,v in TODO.items() if v['until'] and v['until'] in TODO],'a stand-in must be a finished drawing'
# The figure of a speaker starts with this name.
FIGURE={'Рин':'rin','Нана':'nana','Мио':'mio','Ая':'aya','Юки':'yuki','Кэй':'kei','Сота':'sota','Дзюн':'jun','Мори':'mori','Хозяин':'cafe-owner','Исида':'ishida','Танабэ':'tanabe','Ито':'ito','Начальник':'boss','Хара':'hara','Окада':'okada','Диспетчер':'nana-headset','Кита':'kita','Аоки':'aoki','Сакаки':'sakaki','Кудо':'kudo','Мики':'miki','Судзуки':'suzuki','Фудзита':'fujita','Мидори':'midori','Врач':'doctor','Медсестра':'nurse','Мацуи':'matsui','Тору':'toru','Канэда':'kaneda','Смотритель':'museum-keeper','Парень':'sleeper','Служитель':'bureau-clerk','Мальчик':'kenta','Девочка':'bow-girl','Гардеробщица':'cloakroom','Ведущий':'host','Служитель бюро':'bureau-clerk','Отец':'father','Мама':'yuki-mother','Старик':'rin-father','Отец Рин':'rin-father','Мидзуно':'kei-father','Мать':'kei-mother','Мать Кэя':'kei-mother','Мама Аи':'aya-mother','Сё':'sho','Муж Исиды':'ishida-husband','Почтальон':'postman','Игрок в углу':'corner-player','Торговка':'fish-seller','Торговец':'radish-seller','Старушка с ведром':'bucket-lady','Женщина с собакой':'dog-lady','Смотрительница':'gallery-guard','Капитан Северных':'north-captain','Незнакомец':'guy','Соседка':'neighbour','Мужчина у печи':'baker','Нана в наушниках':'nana-headset','Старик в подтяжках':'nagata','Господин Нагата':'nagata','Хозяин салона':'salon-owner','Мальчик-динозавр':'dinosaur-boy','Старушка с грибами':'mushroom-lady'}
def figure_of(v): return FIGURE.get(v[1]) or FIGURE.get(v[0],'?')
SLUG=r'[a-z][a-z0-9-]*'
def condition(text,where=''):
    """`nod; !late; 014/015; Нана>=3` becomes lists that the reader and the app check one by one."""
    c=dict(all=[],none=[],any=[],score=[])
    for t in filter(None,(x.strip() for x in text.split(';'))):
        m=re.fullmatch(r'([А-ЯЁа-яё]+) *(>=|<) *(-?\d+)',t)
        if m: assert m[1] in PEOPLE,(where,t);c['score'].append([m[1],m[2],int(m[3])]);continue
        names=t.lstrip('!').split('/')
        assert all(re.fullmatch(r'\d{3}|'+SLUG,n) for n in names),(where,t)
        if t[0]=='!': c['none']+=names
        elif len(names)>1: c['any'].append(names)
        else: c['all']+=names
    return {k:v for k,v in c.items() if v}
def flags(c): return set(c.get('all',[]))|set(c.get('none',[]))|{x for a in c.get('any',[]) for x in a}
def words_of(c):
    out=[]
    if c.get('all'): out.append('было '+', '.join(c['all']))
    for a in c.get('any',[]): out.append('было одно из '+', '.join(a))
    if c.get('none'): out.append('не было '+', '.join(c['none']))
    out+=[f'отношение {p} {"не ниже" if o==">=" else "ниже"} {n}' for p,o,n in c.get('score',[])]
    return '; '.join(out)
def score(text,where):
    out={}
    for t in filter(None,(x.strip() for x in text.split(';'))):
        m=re.fullmatch(r'([А-ЯЁа-яё]+) *([+-]\d)',t);assert m and m[1] in PEOPLE,(where,t);out[m[1]]=int(m[2])
    return out
def frame(line,before,where):
    line,_,note=line.partition(' ; ')
    bg,*who=[x.strip() for x in line.split('|')];who=[x for x in who if x];window=who==['*'];who=[] if window else who
    bg=before['bg'] if bg=='=' and before else bg
    assert bg in BG or TODO.get(bg,{}).get('kind')=='bg',(where,'unknown background',bg)
    for w in who: assert w in FIG or TODO.get(w,{}).get('kind')=='figure',(where,'unknown figure',w)
    assert len(who)<3,(where,line)
    return dict(bg=bg,stand=who,**({'window':True} if window else {}),**({'note':note.strip()} if note else {}))
def guard(line,where):
    """`[nod; !014] text`: the decision or the answer is there only under this condition."""
    m=re.match(r'\[(.+?)\] *(.*)',line)
    return (condition(m[1],where),m[2]) if m else (None,line)
def parse(sid,body):
    """Returns text, beats, show, when. Without marks of this file the text comes back as it is."""
    if not re.search(r'^(\^|!|\?\?|=\?|%%) ?',body,flags=re.M): return body,None,None,None
    main=dict(parts=[],show=[]);beats=[];when=None;cur=None;box=main;beat=option=None;base=None;buf=[]
    def flush():
        t='\n'.join(buf).strip();buf.clear()
        for p in filter(None,(x.strip() for x in re.split(r'\n\s*\n',t))): 
            if box.get('fresh'): box['show'].append(dict(at=len(box['parts']),**cur));box['fresh']=False
            box['parts'].append(p)
    def close():
        nonlocal beat,option,box,cur
        beats.append(beat);beat=option=None;box=main;cur=base;main['fresh']=cur is not None
    for line in body.splitlines()+['']:
        if line.startswith('^ '): when=line[2:].strip();continue
        if line.startswith('! '):
            flush();cur=frame(line[2:],cur,sid)
            if beat and beat['kind']!='if' and not beat['options']: # a frame right after the question belongs to this decision only
                own=cur;beat['screen']={k:own[k] for k in ('bg','stand','window') if k in own};continue
            box['fresh']=True
            if box is main: base=cur
            continue
        if line.startswith('?? ') or line.startswith('=? '):
            flush();assert beat is None,(sid,'a decision inside a decision',line)
            own=None;only,rest=guard(line[3:],sid);a=[x.strip() for x in rest.split('|')]
            if line[0]=='=': beat=dict(at=len(main['parts']),kind='game',opponent=a[0],rank=a[1],size=int(a[2]),options=[])
            else:
                beat=dict(at=len(main['parts']),kind='choice',ask=a[0],options=[])
                if len(a)>1: beat['seconds']=int(a[1]);beat['late']=int(a[2])-1
            if only: beat['when']=only
            if base: beat['screen']={k:base[k] for k in ('bg','stand','window') if k in base}
            continue
        if line.startswith('+ ') and beat and beat['kind']!='if':
            flush();only,rest=guard(line[2:],sid);a=[x.strip() for x in rest.split('|')]+['']*4;cur=own or base
            option=dict(label=a[0],parts=[],show=[],fresh=cur is not None)
            if only: option['when']=only
            if a[1]: option['score']=score(a[1],sid)
            if a[2]: assert re.fullmatch(SLUG,a[2]),(sid,a[2]);option['mark']=a[2]
            if a[3]: option['note']=a[3]
            if a[4]: option['recap']=a[4]
            beat['options'].append(option);box=option;continue
        if line.strip()=='??':
            flush();assert beat and len(beat['options'])>1,(sid,'empty decision');assert sum('when' not in o for o in beat['options'])>0,(sid,'every answer has a condition');assert beat['kind']!='game' or len(beat['options'])==2,sid
            if 'late' in beat: assert 0<=beat['late']<len(beat['options']) and 'when' not in beat['options'][beat['late']],sid
            close();continue
        if line.startswith('%%'):
            flush()
            if line.strip()=='%%': assert beat and beat['kind']=='if',(sid,line);close()
            else:
                if beat and beat['kind']=='if': close()
                assert beat is None,(sid,line);beat=dict(at=len(main['parts']),kind='if',when=condition(line[2:],sid),parts=[],show=[],fresh=base is not None);box=beat
            continue
        buf.append(line)
    flush();assert beat is None,(sid,'the decision is not closed')
    for b in beats:
        for o in (b['options'] if 'options' in b else [b]): o['text']='\n\n'.join(o.pop('parts'));o.pop('fresh',0)
    return '\n\n'.join(main['parts']),beats,main['show'],when
def chunks(s):
    """Every piece of text of a scene with its own frames, and the frame that is on the screen when it starts."""
    def last(n):
        f=[x for x in s['show'] if x['at']<n];return f[-1] if f else None
    yield s,None
    for b in s['beats'] or []:
        for o in (b['options'] if 'options' in b else [b]): yield o,b.get('screen') or last(b['at'])
def every_frame(s):
    """All frames of a scene, those that are there only while the player decides too."""
    return [f for c,_ in chunks(s) for f in c['show']]+[b['screen'] for b in s['beats'] or [] if b.get('screen')]
def check_screen(sid,s):
    """Nobody talks to a bare background: the speaker stands on the screen. Adds who is talking."""
    for c,start in chunks(s):
        cur=start;frames={f['at']:f for f in c['show']}
        for i,p in enumerate(x for x in re.split(r'\n\n+',c['text'])):
            cur=frames.get(i,cur);v=c.get('voices',{}).get(str(i))
            assert cur or not p,(sid,'no picture',p[:60])
            if v and v[0]!='Я':
                if cur.get('window'): assert v[0] in FIGURE or v[1] in FIGURE,(sid,v);continue
                who=[w for w in cur['stand'] if w.startswith(figure_of(v))]
                assert who,(sid,v[0]+' говорит, а на экране никого',cur,p[:60])
def stage_inserts(s):
    """Inserts keyed to the history have no marks of their own: the speaker is put on the screen here, next to the one who spoke before."""
    default={'Нана':'nana','Дзюн':'jun'};ps=re.split(r'\n\n+',s['text'])
    if '[тут]' in ps: # the frame around the marker; it comes back after the inserts
        at=ps.index('[тут]');here=[f for f in s['show'] if f['at']<=at][-1]
        if at+1<len(ps) and not any(f['at']==at+1 for f in s['show']): s['show']=sorted(s['show']+[{**{k:here[k] for k in ('bg','stand','window') if k in here},'at':at+1}],key=lambda f:f['at'])
    for x in s.get('historyInserts',[]):
        f=here if x['position']=='here' else s['show'][0 if x['position']=='before' else -1];cur=dict(bg=x.pop('bg',f['bg']),stand=list(f['stand']));show=[dict(at=0,**cur)];last=None
        for i in range(len([p for p in re.split(r'\n\n+',x['text']) if p.strip()])):
            v=x.get('voices',{}).get(str(i))
            if not v or v[0]=='Я': continue
            n=figure_of(v);n=default.get(v[0],n) if v[1] not in FIGURE else n
            if n=='?': continue
            if not any(w.startswith(n) for w in cur['stand']):
                keep=[w for w in cur['stand'] if last and w.startswith(last)][-1:];cur=dict(bg=cur['bg'],stand=keep+[n])
                if show[-1]['at']==i: show.pop()
                show.append(dict(at=i,**cur))
            last=n
        x['show']=show
def missing(scenes):
    """Drawings that the scenes ask for and the artist has not made yet: name -> scenes."""
    out={}
    for sid,s in scenes.items():
        if not s.get('show'): continue
        for f in every_frame(s):
                for n in [f['bg'],*f['stand']]:
                    if n in TODO: out.setdefault(n,set()).add(sid)
    return {k:sorted(v) for k,v in sorted(out.items())}
def table(scenes):
    """The same staging for people: who is on the screen at every line."""
    out=['# Кадры по репликам\n','Собрано из рукописи, руками не править. Кадр держится до следующей строки таблицы. «Нет рисунка» значит, что он в [списке художнику](../art/TO_DRAW.ru.md), а пока показывать то, что в скобках.\n']
    def nm(n): return f'`{n}`' if n not in TODO else f"`{n}` **нет рисунка** (`{TODO[n]['until'] or 'никого'}`)"
    for sid,s in scenes.items():
        if not s.get('show'): continue
        out.append(f"\n## {sid}. {s['title']}\n");
        if s.get('when'): out.append(f"{s['when']}\n")
        out.append('| С какой строки | Задник | Слева или один | Справа | Примечание |\n|---|---|---|---|---|')
        names={id(s):''}
        for b in s['beats'] or []:
            if b['kind']=='if': names[id(b)]='если '+words_of(b['when'])+': '
            else:
                for o in b['options']: names[id(o)]='ответ «'+o['label'].strip('«»')+'»: '
        for c,_ in chunks(s):
            ps=re.split(r'\n\n+',c['text'])
            for f in c['show']:
                p=ps[f['at']];v=c.get('voices',{}).get(str(f['at']));w=p.split()
                t=names[id(c)]+(v[0]+': ' if v else '')+' '.join(w[:7])+('…' if len(w)>7 else '')
                a=(['в окошке тот, кто пишет'] if f.get('window') else [nm(x) for x in f['stand']])+['','']
                out.append(f"| {t.replace('|','/')} | {nm(f['bg'])} | {a[0]} | {a[1]} | {f.get('note','')} |")
        for b in s['beats'] or []:
            f=b.get('screen');before=[x for x in s['show'] if x['at']<=b['at']]
            if f and b['kind']=='choice' and (not before or (f['bg'],f['stand'])!=(before[-1]['bg'],before[-1]['stand'])):
                a=(['в окошке тот, кто пишет'] if f.get('window') else [nm(x) for x in f['stand']])+['','']
                out.append(f"| решение «{b['ask'].replace('|','/')}» | {nm(f['bg'])} | {a[0]} | {a[1]} | только пока игрок выбирает |")
    return '\n'.join(out)+'\n'
def story_order(scenes):
    """By the time of the story: a scene stands after everything that can lead to it."""
    ways={a:sorted({x for c in s['choices'] for x in (c['to'],c.get('otherwise') or c['to'])}) for a,s in scenes.items()};state={};order=[];before={}
    def walk(a):
        state[a]=1
        for to in ways[a]:
            if state.get(to)==1: continue # two scenes may lead to each other, in any order the reader likes
            before.setdefault(to,[]).append(a)
            if to not in state: walk(to)
        state[a]=2;order.append(a)
    for a in ['001',*sorted(scenes)]:
        if a not in state: walk(a)
    level={}
    for a in order[::-1]: level[a]=1+max([level[x] for x in before.get(a,[])]+[0])
    return sorted(scenes,key=lambda a:(level[a],a))
def drawings(scenes):
    """For the artist: every scene in the order of the story, what it shows and which drawings it takes."""
    big=dict(re.findall(r'\| \d+ \| (`cg-[\w-]+\.webp`) \| (\d{3}) \|',(ROOT/'art/CONCEPT.ru.md').read_text(encoding='utf-8')));big={v:k for k,v in big.items()}
    listed=(ROOT/'art/TO_DRAW.ru.md').read_text(encoding='utf-8');what={}
    for n,d in re.findall(r'^\| `([\w-]+)(?:\.webp|\.png)?` \| (.+?) \|',listed,re.M): what.setdefault(n,d)
    order=story_order(scenes)
    done=sum(1 for s in scenes.values() if s.get('show'))
    out=['# Рисунки для всех сцен\n','Собирается из рукописи при каждой сборке, руками не править. Сцены идут в порядке истории. Виды кадров и стиль описаны в [концепции](CONCEPT.ru.md).\n',f'Переделано сцен: {done} из {len(scenes)}. У них задники, фигуры и новые рисунки точные. У остальных описано, что происходит на экране, а список рисунков уточнится, когда автор переделает сцену. Рисовать сейчас: новое у переделанных сцен и большие иллюстрации.\n']
    for sid in order:
        s=scenes[sid];out.append(f"\n### {sid}. {s['title']}\n")
        if s.get('when'): out.append(f"*{s['when']}*\n")
        if s.get('stage'): out.append(s['stage']+'\n')
        if sid in big: out.append(f"- **Большая иллюстрация:** {big[sid]}, описание в концепции")
        if not s.get('show'): out.append('- Сцена ещё не переделана');continue
        bgs,figs=[],[]
        for f in every_frame(s):
                if f['bg'] not in bgs: bgs.append(f['bg'])
                figs+=[w for w in f['stand'] if w not in figs]
        ready=lambda names: ', '.join(f'`{n}`' for n in names if n not in TODO)
        if ready(bgs): out.append('- Готовые места: '+ready(bgs))
        if ready(figs): out.append('- Готовые фигуры: '+ready(figs))
        for n in bgs+figs:
            if n in TODO: out.append(f'- **Нарисовать** `{n}`: '+what.get(n,'описание в списке художнику'))
    return '\n'.join(out)+'\n'
def artist(scenes):
    """One list for the artist: every drawing once, in the order in which the reader meets it."""
    listed=(ROOT/'art/TO_DRAW.ru.md').read_text(encoding='utf-8');concept=(ROOT/'art/CONCEPT.ru.md').read_text(encoding='utf-8');what={}
    for n,d in re.findall(r'^\| (?:\d+ \| )?`([\w-]+)\.(?:webp|png)` \| (.+?) \|',listed,re.M): what.setdefault(n,d)
    for n,d in re.findall(r'^\| \d+ \| `(cg-[\w-]+)\.webp` \| \d{3} \| (.+?) \|',concept,re.M): what[n]=d
    need=missing(scenes);first={}
    for k,sid in enumerate(story_order(scenes)):
        if not scenes[sid].get('show'): continue
        for f in every_frame(scenes[sid]):
                for n in [f['bg'],*f['stand']]: first.setdefault(n,k)
    names=sorted(need,key=lambda n:first[n]);assert not [n for n in names if n not in what],[n for n in names if n not in what]
    fixes=re.findall(r'^\| `([\w-]+-v\d)` \| (.+?) \| ([\d, –]+) \|',listed,re.M)
    groups=[('Места и крупные планы','Людей нет, если в описании не сказано другое. 764 × 508, `.webp`, папка `novel-art/2.24/bg/`. Внизу спокойная зона для фигур и текста.',[n for n in names if TODO[n]['kind']=='bg' and not n.startswith('cg-')]),
            ('Фигуры','Один человек по пояс, прозрачный фон. 1024 × 1536, `.png`, папка `novel-art/characters/figures/`. Лицо, волосы и рост как у готовой фигуры из последней колонки.',[n for n in names if TODO[n]['kind']=='figure']),
            ('Большие иллюстрации','Люди и место вместе, фигуры поверх не ставим. 1528 × 1016, `.webp`, папка `novel-art/3.0/scenes/`. Важное держать в средней трети по ширине.',[n for n in names if n.startswith('cg-')])]
    out=['# Художнику: полный список рисунков\n','Собирается из рукописи при каждой сборке, руками не править. Каждый рисунок записан один раз, порядок как в истории. Стиль и правила: [концепция](CONCEPT.ru.md). Подробности, позиции на досках, исправления готовых фигур и главный экран: [TO_DRAW.ru.md](TO_DRAW.ru.md). Что видно в каждой сцене: [SCENES.ru.md](SCENES.ru.md).\n','| Что | Рисунков |\n|---|---:|']
    out+=[f'| {t} | {len(l)} |' for t,_,l in groups]+[f'| Исправить в сданном | {len(fixes)} |','| Главный экран | 5, каждый в двух форматах |']
    for t,rule,l in groups:
        out.append(f'\n## {t}\n\n{rule}\n\n| № | Файл | Что нарисовать | Сцены | {"Взять за образец" if t!="Большие иллюстрации" else "Место действия"} |\n|---:|---|---|---|---|')
        out+=[f"| {i+1} | `{n}` | {re.sub(r'^764 × 508, (`[^`]+`|там же)[.] ','',what[n])} | {', '.join(need[n])} | {('`'+TODO[n]['until']+'`') if TODO[n]['until'] else 'нет'} |" for i,n in enumerate(l)]
    if fixes:
        out.append('\n## Исправить в сданном\n\nСтарый файл не перезаписывать, новый положить рядом, в ту же папку.\n\n| Файл | Что исправить | Сцены |\n|---|---|---|')
        out+=[f'| `{n}` | {w} | {k} |' for n,w,k in fixes]
    out.append('\n## Главный экран\n\nРазмеры и правила в [части 5](TO_DRAW.ru.md#5-главный-экран).\n\n| Рисунок | Что нарисовать |\n|---|---|')
    out+=[f'| `{n}` | {d} |' for n,d in re.findall(r'^\| `(title-[\w-]+)` \| (.+?) \|',listed,re.M)]
    return '\n'.join(out)+'\n'
def manuscript(s,marked):
    """The scene as markdown: the common text with the decisions in their places."""
    out=[];ps=re.split(r'\n\n+',s['text']);done=0
    def part(a,b): return marked('\n\n'.join(ps[a:b]),{str(int(k)-a):v for k,v in s.get('voices',{}).items() if a<=int(k)<b})
    if s.get('when'): out.append('*'+s['when']+'*')
    for b in s.get('beats') or []:
        only='если '+words_of(b['when'])+': ' if b['kind']!='if' and 'when' in b else ''
        if b['at']>done: out.append(part(done,b['at']));done=b['at']
        if b['kind']=='if': out.append('> Только если '+words_of(b['when'])+':\n\n'+marked(b['text'],b.get('voices')));continue
        out.append(f"**ПАРТИЯ: {b['opponent']}, {b['rank']}, доска {b['size']}×{b['size']}**" if b['kind']=='game' else '**РЕШЕНИЕ. '+only+b['ask']+'**'+(f" ({b['seconds']} с, потом «{b['options'][b['late']]['label']}»)" if 'seconds' in b else ''))
        for o in b['options']:
            tail='; '.join((['только если '+words_of(o['when'])] if 'when' in o else [])+[f'{k} {v:+d}' for k,v in o.get('score',{}).items()]+([o['note']] if 'note' in o else []))
            out.append(f"▸ **{o['label']}**"+(f' *({tail})*' if tail else '')+(('\n\n'+marked(o['text'],o.get('voices'))) if o['text'] else ''))
    if done<len(ps): out.append(part(done,len(ps)))
    return '\n\n'.join(out)
def relations(scenes):
    """Who changes his mind about the hero, where and why."""
    rows={p:[] for p in PEOPLE}
    for sid,s in scenes.items():
        for b in s.get('beats') or []:
            best={}
            for o in b.get('options',[]):
                for p,n in o.get('score',{}).items():
                    if p in rows: rows[p].append((sid,s['title'],o['label'],n,o.get('note','')))
    out=['# Отношения за кулисами\n','Собрано из рукописи, руками не править. Игрок чисел не видит, он видит тон, лицо и приглашения.\n','| Кто | Случаев | Сцен | Больше всего можно набрать |\n|---|---:|---:|---:|']
    for p,l in rows.items():
        top=sum(max([0]+[o.get('score',{}).get(p,0) for o in b.get('options',[])]) for s in scenes.values() for b in s.get('beats') or [])
        out.append(f'| {p} | {len(l)} | {len({x[0] for x in l})} | {top} |')
    for p,l in rows.items():
        if not l: continue
        out.append(f'\n## {p}\n\n| Сцена | Что делает игрок | Отношение | Тихая пометка |\n|---|---|---:|---|')
        out+=[f'| {a}. {t} | {lab} | {n:+d} | {note} |' for a,t,lab,n,note in l]
    return '\n'.join(out)+'\n'
