#!/usr/bin/env python3
"""Check complete storyboard coverage, provenance, assets and route metadata."""
import collections, hashlib, json, subprocess
from pathlib import Path
HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[1]
from build_storyboards import AUTHOR, SOURCE, ASSETS, MANIFEST, W, H
data=json.loads((HERE/'scene-plan.json').read_text())
catalog=json.loads((HERE/'approved_panels.json').read_text())
author=json.loads(subprocess.check_output(['git','show',f'{AUTHOR}:{SOURCE}'],cwd=ROOT))
assert data['authorCommit']==AUTHOR
assert data['storyVersion']==author['version']=='2.19-draft'
assert data['sourceSha256']==hashlib.sha256(json.dumps(author,ensure_ascii=False,sort_keys=True).encode()).hexdigest()
assert list(author['scenes'])==[s['id'] for s in data['scenes']]
assert data['sceneCount']==len(data['scenes'])==295
panels=[];condition_count=0
for s in data['scenes']:
    src=author['scenes'][s['id']]
    assert s['stage']==src['stage'] and s['title']==src['title']
    assert len(s['conditions'])==len(src.get('historyInserts',[]))
    for i,(a,b) in enumerate(zip(s['conditions'],src.get('historyInserts',[]))):
        assert a['index']==i and a['visualStatus']=='conditional_direction_pending'
        assert all(a[k]==v for k,v in b.items() if k not in ('text','voices'))
    condition_count+=len(s['conditions'])
    assert sum(p['role']=='key_layered_review' for p in s['shots'])==1
    for p in s['shots']:
        assert p['panelId'].startswith(s['id']+'-')
        assert p['size']==[W,H] and 0<=p['cell'][0]<3 and 0<=p['cell'][1]<4
        assert (HERE/p['sheet']).is_file()
        if 'cg' in p:assert (HERE/p['cg']).is_file()
        if 'background' in p:assert p['background'] in MANIFEST['backgrounds'] or (HERE/'plates'/f"{p['background']}.webp").is_file()
        for a in p.get('cast',[]):
            c=MANIFEST['characters'][a['character']]
            assert a['head'] in c['heads'] and a['body'] in c['bodies']
            if 'pose' in a:assert a['pose'] in MANIFEST['poses']
        panels.append(p)
assert condition_count==531
assert len(panels)==data['shotCount']==len({p['panelId'] for p in panels})==len({(p['sheet'],tuple(p['cell'])) for p in panels})
sheets=sorted({p['sheet'] for p in panels})
assert sheets==[f'boards/{p.name}' for p in sorted((HERE/'boards').glob('sheet-*.webp'))]
def dimensions(p):
    return tuple(map(int,subprocess.check_output(['identify','-format','%w %h',str(p)]).split()))
for f in sheets:
    assert dimensions(HERE/f)==(W*3,H*4), f
for k,v in catalog['plates'].items():
    assert (HERE/'source'/f"{v['source']}.png").is_file()
    assert dimensions(HERE/'plates'/f'{k}.webp')[0]>800
for group in ('sceneCG','conditionalCG','januaryCG','portraits','props'):
    for k,v in catalog[group].items():
        assert (HERE/v['file']).is_file() and (HERE/'source'/f"{v['source']}.png").is_file()
for p in catalog['props'].values():
    assert subprocess.check_output(['identify','-format','%[opaque]',str(HERE/p['file'])]).decode()=='False'
scenes={s['id']:s for s in data['scenes']}
prologue=scenes['175']['shots'][0]
assert prologue['forbids']==['041'] and prologue['position']=='before' and prologue['role']=='conditional_prologue_cg'
assert all('sota' not in [x['character'] for x in p.get('cast',[])] for p in scenes['175']['shots'] if p['role']=='key_layered_review')
assert {tuple(p['requires']) for p in scenes['260']['shots'] if p['role']=='conditional_cast'}=={('014',),('015',)}
assert 'SAME place' in scenes['260']['visualNotes']
for sid in ['141','152','153','156','272']:
    assert 'red_envelope' in scenes[sid]['props']
for sid in ['034','263']:
    assert 'pink_pen_uncapped' in scenes[sid]['props']
assert {p['route'] for p in scenes['291']['shots'] if p['role']=='conditional_route'}=={'163','164','164-203','165'}
assert {p['route'] for p in scenes['291']['shots'] if p['role']=='conditional_route_cg'}=={'163','164','165'}
for p in scenes['291']['shots']:
    if p['role'] in ('conditional_route','conditional_route_cg'):
        assert p['requires']==p['route'].split('-')
        assert p['forbids']==(['203'] if p['route']=='164' else [])
# Static review art is never an in-engine game asset, no new source under android/.
roles=collections.Counter(p['role'] for p in panels)
print('PASS',data['sceneCount'],'scenes;',len(panels),'panels;',len(sheets),'sheets;',condition_count,'conditional inserts indexed;')
print('PASS',len(catalog['plates']),'plates;',len(catalog['sceneCG'])+len(catalog['conditionalCG'])+len(catalog['januaryCG']),'CG candidates;',len(catalog['props']),'alpha props;',len(catalog['portraits']),'portrait; exact source, dimensions, links, route guards.')
print(dict(roles))
# Human-readable index, relative links work directly from the git tree.
lines=['# Раскадровка 2.19: указатель сцен','',
       'Каждая строка ведёт к листу с кадрами. Координаты Ячейки: столбец, ряд (от 1).',
       'Первый кадр обычно технический эскиз из слоёв; CG и другие кадры остаются кандидатами, не финальной режиссурой.','',
       '| Сцена | Название | Кадры (лист · ячейка) | Условные вставки |',
       '|---|---|---|---:|']
for s in data['scenes']:
    links=[]
    for p in s['shots']:
        x,y=p['cell'];idx=Path(p['sheet']).stem.split('-')[-1]
        links.append(f"[{idx} · {x+1},{y+1}]({p['sheet']})")
    lines.append(f"| {s['id']} | {s['title'].replace('|','/')} | {'; '.join(links)} | {len(s['conditions'])} |")
(HERE/'SCENE_INDEX.ru.md').write_text('\n'.join(lines)+'\n')
