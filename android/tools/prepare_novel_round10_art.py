#!/usr/bin/env python3
"""Extract reviewed illustration sheets; preserve exact game positions as separately rendered diagrams.

Source sheets may contain rejected panels. Only the explicit panel list below is
packaged. No generated diagram is used as a playable Go position.
"""
import hashlib
import json
import subprocess
import tempfile
from pathlib import Path

from novel_teaching_board import draw_board, positions

ANDROID = Path(__file__).resolve().parents[1]
ROOT = ANDROID / 'assets/novel'
SOURCE = ANDROID / 'novel-review/source/round10'
MANIFEST = ROOT / 'manifest.json'

# Background id, source sheet, panel (row-major), season, location, board state.
# A "pair" or "active" legacy id may now be a clean plate: actual participants
# and board position are supplied by the narrative/game controller.
BACKGROUNDS = [
    ('school_rain', 'school', 0, 'autumn', 'school', 'empty'),
    ('school_empty_winter', 'school', 1, 'winter', 'school', 'empty'),
    ('school_winter', 'school', 1, 'winter', 'school', 'empty'),
    ('school_closing', 'school', 2, 'winter', 'school', 'empty'),
    ('school_closing_autumn', 'school', 3, 'autumn', 'school', 'empty'),
    ('school_autumn', 'school-states', 0, 'autumn', 'school', 'empty'),
    ('school_empty_autumn', 'school-states', 0, 'autumn', 'school', 'empty'),
    ('school_half_lit', 'school-states', 1, 'winter', 'school', 'empty'),
    ('school_saved', 'school', 1, 'winter', 'school', 'empty'),
    ('school_dance', 'school-states', 2, 'winter', 'school', 'none'),
    ('school_empty_spring', 'school-states', 3, 'spring', 'school', 'empty'),
    ('school_closed_door', 'january', 1, 'winter', 'school corridor', 'none'),
    ('school_closed_inside', 'january', 2, 'winter', 'school', 'none'),
    ('corridor_autumn', 'rooms', 3, 'autumn', 'school corridor', 'none'),
    # Late-night tournament hall and the other variants use a consistent plate.
    ('hall_empty_winter', 'room-corrected', 2, 'winter', 'tournament hall', 'empty'),
    ('hall_pair_empty_night', 'room-corrected', 2, 'winter', 'tournament hall', 'empty'),
    ('hall_pair_empty', 'room-corrected', 2, 'winter', 'tournament hall', 'empty'),
    ('hall_pair_winter', 'room-corrected', 2, 'winter', 'tournament hall', 'empty'),
    ('hall_active_snow', 'room-corrected', 2, 'winter', 'tournament hall', 'empty'),
    ('hall_empty_autumn', 'room-corrected', 1, 'autumn', 'tournament hall', 'empty'),
    ('hall_pair_autumn', 'room-corrected', 1, 'autumn', 'tournament hall', 'empty'),
    ('hall_active_rain', 'room-corrected', 1, 'autumn', 'tournament hall', 'empty'),
    ('hall_cleared', 'room-corrected', 3, 'autumn', 'tournament hall', 'empty'),
    ('cafe_autumn', 'cafe', 0, 'autumn', 'cafe', 'empty'),
    ('cafe_empty_autumn', 'cafe', 0, 'autumn', 'cafe', 'empty'),
    ('cafe_winter', 'cafe', 1, 'winter', 'cafe', 'empty'),
    ('cafe_empty_winter', 'cafe', 1, 'winter', 'cafe', 'empty'),
    ('cafe_winter_day', 'cafe', 2, 'winter', 'cafe', 'empty'),
    ('cafe_after_close', 'cafe', 3, 'winter', 'cafe', 'empty'),
    ('fair_market_day', 'market-corrected', 0, 'winter', 'covered market', 'none'),
    ('school_seventh_close', 'closeups', 1, 'winter', 'school', 'empty'),
    ('hall_table_close', 'closeups', 2, 'winter', 'tournament hall', 'empty'),
    ('fair_market_booth', 'market-corrected', 1, 'winter', 'covered market', 'empty'),
    ('fair_chestnut_booth', 'market-corrected', 2, 'winter', 'covered market', 'none'),
    ('fair_prize_booth', 'market-corrected', 3, 'winter', 'covered market', 'none'),
    ('entry_winter', 'market-entry', 3, 'winter', 'school entrance', 'none'),
    ('laundry', 'laundry', 0, 'winter', 'laundry', 'none'),
    ('museum_covered', 'details', 1, 'winter', 'museum', 'none'),
    ('museum', 'details', 2, 'winter', 'museum', 'none'),
]
# Only 12 opponent ids from the author's club/fair arrays, with no player avatars reused.
PORTRAITS = [
    ('courier', 'portraits', 0, 4), ('ono', 'portraits-corrected', 0, 2),
    ('riku', 'portraits', 2, 4), ('fujita', 'portraits', 3, 4),
    ('thomas', 'portraits', 4, 4), ('midori', 'portraits', 5, 4),
    ('saki', 'portraits', 6, 4), ('isikawa', 'portraits', 7, 4),
    ('candy', 'portraits', 8, 4), ('twins', 'portraits-corrected', 1, 2),
    ('chestnut', 'portraits', 10, 4), ('student', 'portraits', 11, 4),
    ('cafe_owner', 'portraits', 12, 4), ('museum_keeper', 'portraits', 13, 4),
    ('supervisor', 'portraits', 14, 4), ('invited_pro', 'portraits', 15, 4),
    ('courier_dayoff', 'portraits-corrected', 2, 2),
    ('ono_with_husband', 'portraits-corrected', 3, 2),
]
PROPS = ['journal', 'envelopes', 'registration_form', 'table_sign',
         'pink_pen', 'cookie_jar', 'tea_cup', 'four_glasses',
         'phone', 'digital_clock', 'bowls', 'ticket', 'problem_book',
         'crumpled_paper', 'earrings', 'keys']
AUTHOR_ICONS = ['bird_grumpy', 'bird_scarf', 'bird_sleepy', 'bird_startled',
                'book', 'cinema', 'cushion', 'fan', 'mug', 'poster', 'stone']
POSES = ['yuki_pointing', 'nana_pointing_no_earrings', 'kei_seated_back', 'sota_door']

def cmd(*args):
    subprocess.run(['magick', *map(str, args)], check=True)

def size(src):
    return list(map(int, subprocess.check_output(['magick','identify','-format','%w %h',str(src)], text=True).split()))

def source(sheet):
    f = SOURCE / (sheet + '.png')
    if not f.is_file():
        raise FileNotFoundError(f)
    return f

def extract(src, index, cols, rows, dest, inset=2, square=False):
    w,h = size(src)
    x,y = index % cols, index // cols
    assert 0 <= index < cols*rows
    l,r = w*x//cols+inset,w*(x+1)//cols-inset
    t,b = h*y//rows+inset,h*(y+1)//rows-inset
    dest.parent.mkdir(parents=True, exist_ok=True)
    args=[src, '-crop', f'{r-l}x{b-t}+{l}+{t}', '+repage']
    if square:
        args += ['-gravity','Center','-crop', f'{min(r-l,b-t)}x{min(r-l,b-t)}+0+0','+repage']
    cmd(*args, '-strip', '-define','webp:lossless=true','-quality','100', dest)
    return [x,y,cols,rows]

def metadata(src, dest, panel):
    return {'file':str(dest.relative_to(ROOT)), 'source':str(src.relative_to(ANDROID)),
            'sourceSha256':hashlib.sha256(src.read_bytes()).hexdigest(),
            'panel':panel, 'size':size(dest)}

def backgrounds(manifest):
    for id,sheet,idx,season,location,state in BACKGROUNDS:
        src=source(sheet); dest=ROOT/'backgrounds'/f'{id}.webp'
        cols=rows=1 if sheet=='laundry' else 2
        panel=extract(src, idx, cols, rows, dest, inset=0 if cols==1 else 2)
        manifest['backgrounds'][id] = {**metadata(src,dest,panel),
            'location':location,'season':season,'boardState':state,
            'artRevision':'round10-clean-plate'}

def teaching(manifest):
    # Plate face coordinates are measured on the actual extracted new panel.
    # No AI-drawn stones or mirrored SGF coordinates are used.
    src=source('room-corrected')
    rect = [329, 64, 183, 157]  # inner wooden face; 883x439 crop
    with tempfile.TemporaryDirectory() as tmp:
        plate=Path(tmp)/'plate.webp'
        panel=extract(src,0,2,2,plate)
        x,y,w,h=rect
        assert w>0 and h>0 and x+w<=size(plate)[0] and y+h<=size(plate)[1], rect
        p=positions()
        for name,position,presenter in [
            ('school_review','ko_capture','nana'),
            ('school_review_empty','ko_capture',None),
            ('school_yuki_lecture','alphago_lee_sedol_game4_move78','yuki'),
            ('school_yuki_private','local_review','yuki'),
        ]:
            diagram=Path(tmp)/'diagram.png'
            draw_board(p[position],diagram)
            dest=ROOT/'backgrounds'/f'{name}.webp'
            # Exact Go diagram must stay unobstructed; presenter is separate.
            cmd(plate,'(',diagram,'-resize',f'{w}x{h}!',')','-geometry',f'+{x}+{y}',
                '-compose','over','-composite','-strip','-define','webp:lossless=true','-quality','100',dest)
            manifest['backgrounds'][name]={**metadata(src,dest,panel), 'location':'school',
                'season':'winter','boardState':'empty','artRevision':'round10-clean-plate',
                'teachingBoard':{'position':position,'rect':rect,'source':'teaching_positions.json'},
                'presenter':presenter, 'presenterLayer':'separate'}

def small_board(n, cells, target):
    """Exact empty or authored 9/13/19-point surface, not an invented played position."""
    assert n in (9, 13, 19) and len(cells) == n*n and set(cells) <= set('.BW')
    side,margin=380,20
    step=(side-2*margin)/(n-1)
    end=side-margin
    args=['-size',f'{side}x{side}','gradient:#f6c169-#eeb050',
          '-fill','none','-stroke','#67411f','-strokewidth','1.2']
    for j in range(n):
        k=margin+j*step
        args+=['-draw',f'line {margin},{k} {end},{k} line {k},{margin} {k},{end}']
    h={9:[(2,2),(2,6),(4,4),(6,2),(6,6)],
       13:[(3,3),(3,9),(6,6),(9,3),(9,9)],
       19:[(i,j) for i in (3,9,15) for j in (3,9,15)]}[n]
    for i,j in h:
        x,y=margin+i*step,margin+j*step
        args+=['-fill','#67411f','-stroke','none','-draw',f'circle {x},{y} {x+step*.10},{y}']
    for idx,cell in enumerate(cells):
        if cell=='.': continue
        x,y=margin+(idx%n)*step,margin+(idx//n)*step
        args+=['-fill','#282321' if cell=='B' else '#f7ead5','-stroke','#453328',
               '-strokewidth','.8','-draw',f'circle {x},{y} {x+step*.43},{y}']
    cmd(*args,target)

def puzzle_booth(manifest):
    src=source('closeups');data=json.loads((SOURCE/'puzzle-positions.json').read_text())
    puzzles=data['problems']
    assert len(puzzles)==3
    # Measured inner faces on the extracted artwork. The diagrams are the
    # author's three actual fair problems, not the scene-specific missing stone.
    rects=[(371,184,103,112),(508,184,110,112),(651,184,110,112)]
    with tempfile.TemporaryDirectory() as td:
        td=Path(td);plate=td/'plate.webp';panel=extract(src,0,2,2,plate)
        args=[plate]
        for j,(p,(x,y,w,h)) in enumerate(zip(puzzles,rects)):
            target=td/f'problem-{j}.png'
            small_board(9,p['board'],target)
            args+=['(',target,'-resize',f'{w}x{h}!',')','-geometry',f'+{x}+{y}','-compose','over','-composite']
        dest=ROOT/'backgrounds/fair_puzzle_booth.webp'
        cmd(*args,'-strip','-define','webp:lossless=true','-quality','100',dest)
        manifest['backgrounds']['fair_puzzle_booth']={**metadata(src,dest,panel),'location':'covered market','season':'winter','boardState':'none','artRevision':'round10-clean-plate','puzzleIds':[p['id'] for p in puzzles],'puzzleSource':'novel-review/source/round10/puzzle-positions.json'}

def extras(manifest):
    portraits={}
    for id,sheet,i,n in PORTRAITS:
        src=source(sheet);dest=ROOT/'portraits'/f'{id}.webp'
        panel=extract(src,i,n,n,dest,square=True)
        portraits[id]=metadata(src,dest,panel)
    manifest['portraits']=portraits
    props={}
    for i,id in enumerate(PROPS):
        src=source('props');dest=ROOT/'props'/f'{id}.webp'
        panel=extract(src,i,4,4,dest,inset=0)
        props[id]={**metadata(src,dest,panel),'transparent':True}
    for id in AUTHOR_ICONS:
        src=SOURCE/'author-icons'/f'{id}.svg'
        dest=ROOT/'props'/f'{id}.webp'
        with tempfile.TemporaryDirectory() as td:
            raw=Path(td)/'icon.png'
            subprocess.run(['inkscape',str(src),'--export-type=png',f'--export-filename={raw}',
                            '--export-width=256','--export-height=256'],check=True)
            cmd(raw,'-strip','-define','webp:lossless=true','-quality','100',dest)
        props[id]={**metadata(src,dest,None),'transparent':True,'authorIcon':True}
    # Cropped inset only: do not use the rejected corridor surroundings.
    src=source('closeups')
    dest=ROOT/'props/seven_memberships.webp'
    cmd(src,'-crop','327x218+1375+503','+repage','-strip','-define','webp:lossless=true','-quality','100',dest)
    props['seven_memberships']={**metadata(src,dest,[1,1,2,2]),'transparent':False,'crop':[1375,503,327,218]}
    for n in (9,13,19):
        dest=ROOT/'props'/f'board{n}_empty.webp'
        with tempfile.TemporaryDirectory() as td:
            raw=Path(td)/'board.png';small_board(n,'.'*(n*n),raw)
            cmd(raw,'-strip','-define','webp:lossless=true','-quality','100',dest)
        props[f'board{n}_empty']={'file':str(dest.relative_to(ROOT)),'size':size(dest),'transparent':False,'proceduralBoard':n}
    manifest['props']=props
    poses={}
    for i,id in enumerate(POSES):
        src=source('poses');dest=ROOT/'poses'/f'{id}.webp'
        panel=extract(src,i,2,2,dest,inset=0)
        poses[id]={**metadata(src,dest,panel),'transparent':True,'character':id.split('_')[0]}
    manifest['poses']=poses

def main():
    manifest=json.loads(MANIFEST.read_text())
    backgrounds(manifest)
    teaching(manifest)
    puzzle_booth(manifest)
    extras(manifest)
    for id in ('fair_market','fair_tents_autumn','fair_tents_winter','cafe_empty_spring'):
        manifest['backgrounds'][id]['artStatus']='deprecated_reference_only'
    manifest['artRevision']={'name':'round10', 'authorCommit':'a7de5ee5092eec58c35573b20e4e7ae210cf952d',
        'editorCommit':'708fd7e9cda6b2e40d9a195c0305ce9c487051c5',
        'storyVersion':'2.17-draft', 'note':'Art package only; existing manual preview is still 2.15.'}
    MANIFEST.write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n')
    print('Round 10:', len(BACKGROUNDS)+5,'background entries;',len(PORTRAITS),'portraits;',len(manifest['props']),'props;',len(POSES),'poses.')

if __name__=='__main__':
    main()
