#!/usr/bin/env python3
"""Extract authored art sheets (not runtime Android assets) using ImageMagick."""
import json, subprocess
from pathlib import Path
HERE=Path(__file__).resolve().parent
def run(*args):
    subprocess.run([str(x) for x in args],check=True)
def crop(source, target, cell=None, transparent=False):
    src=HERE/'source'/f'{source}.png'
    dst=HERE/target
    dst.parent.mkdir(parents=True,exist_ok=True)
    w,h=map(int,subprocess.check_output(['identify','-format','%w %h',str(src)]).split())
    a=['convert',src]
    if cell is not None:
        x,y=cell
        x0,x1=w*x//2,w*(x+1)//2
        y0,y1=h*y//2,h*(y+1)//2
        # Trim two pixels of the panel boundary. Preserve the entire composition.
        a+=['-crop',f'{x1-x0-4}x{y1-y0-4}+{x0+2}+{y0+2}','+repage']
    if transparent:
        # Key flat green only; do not alter colors in the drawn prop.
        a+=['-alpha','set','-fuzz','16%','-transparent','#00ff00','-trim','+repage']
    a+=['-quality','91',dst]
    run(*a)
plates={
'hall_table_close_corrected':('locations-fixes',(0,0)),
'school_seventh_close_corrected':('locations-fixes',(0,1)),
'hall_cleared_winter':('hall-cleared-winter',None),
'school_closed_inside_corrected':('school-glass-door',None),
'cafe_window_autumn':('cafe-window-two-boards',(0,0)),
'cafe_window_winter':('cafe-window-two-boards',(1,0)),
'cafe_window_late':('cafe-window-two-boards',(0,1)),
'cafe_window_day':('cafe-window-two-boards',(1,1)),
}
if (HERE/'source/night-school-lighting.png').exists():
    plates.update({
    'school_winter_corrected':('night-school-lighting',(0,0)),
    'school_empty_winter_corrected':('night-school-lighting',(1,0)),
    'school_closing_corrected':('night-school-lighting',(0,1)),
    'school_half_lit_corrected':('night-school-lighting',(1,1))})
if (HERE/'source/round11-corrected-scenes.png').exists():
    plates['cafe_window_9pm']=('cafe-window-nine-exact',None)
if (HERE/'source/school-glass-door-exact.png').exists():
    plates['school_closed_inside_corrected']=('school-glass-door-exact',None)
for key,(src,cell) in plates.items():crop(src,f'plates/{key}.webp',cell)
# CGs are candidates for editorial acceptance; never use as actual interactive board.
candidates={
'001':('opening-and-review',(0,0),'Opening, a first-game impression. Check actual board, cast and angle.'),
'006':('opening-and-review',(1,0),'Group staging concept, verify eight named students, Mori, hero and standings.'),
'157':('group',(0,0),'Crowded cafe. Verify all ten named attendees, six signatures and stained seventh line.'),
'207':('group',(1,0),'Vote, not the preceding signature close-up. Check attendees and votes.'),
'224':('mio-aya',(1,0),'Letter and Aya, but exact location differs; REJECT as final shot.'),
'230':('fair-scenes',(0,0),'Rin at puzzle stand; diagrams and board not for gameplay.'),
'231':('fair-scenes',(1,0),'Nana in viewpoint companion’s hat; protagonist appearance is provisional.'),
'232':('fair-scenes',(0,1),'Mio counting chestnuts; second beat only.'),
'234':('fair-scenes',(1,1),'Yuki at market with two bags; later 9x9 play separate.'),
'265':('finale',(0,0),'Kei from behind, school cafe during daylight. Clock and schedule still need precise insert.'),
'275':('group',(1,1),'Aya opens journal and Mori receives letter; exact cast subject to check.'),
'293':('finale',(0,1),'Station image, ticket and phone; not exact nine return tickets insert.'),
'294':('finale',(1,1),'New city with boxes, river and phone. Interface text is not final.'),
'295':('mio-aya',(1,1),'Aya with phone, protagonist as partial foreground; maintain distance.'),
}
# Retain every original source sheet but do not include known contradictory panels in scene CG list.
sceneCG={}
for sid,(source,cell,note) in candidates.items():
    if 'REJECT' in note:continue
    target=f'cg/{sid}-{source}-{cell[0]}{cell[1]}.webp';crop(source,target,cell)
    sceneCG[sid]={'file':target,'quality':'concept_needs_review','note':note,'source':source,'cell':list(cell)}
# For the main scene 175, the door prologue belongs ONLY to routes without 041.
conditional={}
if (HERE/'source/round11-corrected-scenes.png').exists():
    for sid,cell,note in [
      ('260',(0,0),'Mio and Jun discuss the same place in winter tournament hall; hero and actual partner remain outside this close-up. The drawn position is decorative, not a playable diagram.'),
      ('175',(1,0),'Conditional prologue, only if 041 is absent; do not use for the main school scene.'),
      ('137',(0,1),'Hero alone at the window table, before Yuki returns. Clock hands show 9, two Go boards in background, both left.'),
      ('098',(1,1),'Aya and hero dancing in cleared winter tournament hall. Bare wrist and bag visible. Phone is on edge table rather than sill, still review.'),
    ]:
        target=f'cg/{sid}-round11-corrected.webp'
        src='cafe-window-nine-exact' if sid=='137' else 'round11-corrected-scenes'
        coord=None if sid=='137' else cell
        crop(src,target,coord)
        item={'file':target,'quality':'concept_needs_review','note':note,'source':src,'cell':list(coord) if coord else None}
        if sid=='175':conditional[sid]={**item,'forbids':['041'],'position':'before'}
        else:sceneCG[sid]=item
if (HERE/'source/yuki-aya-mori.png').exists():
    for sid,cell,note in [
      ('135',(0,0),'First kiss: two unequal pie pieces, two forks, a subtle absorbed tea mark instead of glossy droplets, napkins, same side of table. Use only after this scene is selected.'),
      ('139',(1,0),'Yuki scarf, very discreet flour at cuff, matching ceramic tea cup, clock, checkmark cards. Exact card text still needed.'),
      ('224',(0,1),'Aya by school cabinet, letter and phone behind her. Exact final line is a separate text insert.'),
      ('175',(1,1),'Main scene with Mori and crowded coat rack; the drawn bracket is decorative, actual schedule separate.'),
    ]:
        target=f'cg/{sid}-yuki-aya-mori.webp'
        src='yuki-sleeves-corrected' if sid in ('135','139') else 'yuki-aya-mori'
        crop(src,target,cell)
        sceneCG[sid]={'file':target,'quality':'concept_needs_review','note':note,'source':src,'cell':list(cell)}
januaryCG={}
if (HERE/'source/january-routes.png').exists():
    for route,cell,note in [
      ('main',(0,0),'Sota holds open the heavy front door with his foot, common to all branches.'),
      ('163',(1,0),'Seven membership cards in a frame above coat rack; blank names to avoid fixing the actual signatories.'),
      ('164',(0,1),'View from cafe corridor: four non-identifiable backs behind glass with pro. Final dynamic cast not painted.'),
      ('165',(1,1),'Two boards, four seated players, others with cups, dancers visible beyond. Faceless placeholders are deliberate staging only; final group must be resolved.'),
    ]:
        target=f'cg/291-{route}.webp'
        crop('january-routes',target,cell)
        item={'file':target,'quality':'concept_needs_review','note':note,'source':'january-routes','cell':list(cell)}
        if route=='main':sceneCG['291']=item
        else:januaryCG[route]=item
if (HERE/'source/portrait-and-props.png').exists():
    for name,cell,src in [('ono_with_husband_corrected',(0,0),'portraits'),('pink_pen_capped',(1,0),'props'),('pink_pen_uncapped',(0,1),'props'),('red_envelope',(1,1),'props')]:
        crop('portrait-and-props',f'{src}/{name}.webp',cell,src=='props')
data={'scope':'art-only; not editorial approval. Corrected plates and provisional scene CGs.',
      'plates':{k:{'source':v[0],'cell':v[1]} for k,v in plates.items()},
      'sceneCG':sceneCG,'conditionalCG':conditional,'januaryCG':januaryCG,
      'portraits':{'ono_with_husband_corrected':{'file':'portraits/ono_with_husband_corrected.webp','source':'portrait-and-props','cell':[0,0],'original':'ono_with_husband','clubPerson':'ono','variantLabel':'Госпожа Оно, сегодня с мужем'}},
      'props':{
        'pink_pen_capped':{'file':'props/pink_pen_capped.webp','source':'portrait-and-props','cell':[1,0],'original':'pink_pen','scenes':['034','157']},
        'pink_pen_uncapped':{'file':'props/pink_pen_uncapped.webp','source':'portrait-and-props','cell':[0,1],'original':'pink_pen','scenes':['034','263']},
        'red_envelope':{'file':'props/red_envelope.webp','source':'portrait-and-props','cell':[1,1],'scenes':['141','152','153','156','272']}},
      'rejected':[
      {'source':'yuki-aya-mori','cell':[0,0],'reason':'Exaggerated shiny tea droplets looked like saliva; replaced with subtle fabric stain.'},
      {'source':'yuki-aya-mori','cell':[1,0],'reason':'Large flour splashes looked like suspicious powder; replaced by discreet cuff trace and matching ceramic tea cup.'},
      {'source':'cafe-window','cell':None,'reason':'Original window-table atlas placed a third Go board by counter; replaced by cafe-window-two-boards.'},
      {'source':'round11-corrected-scenes','cell':[0,1],'reason':'Go boards not both aligned left; replaced by cafe-window-nine-exact.'},
      {'source':'locations-fixes','cell':[1,0],'reason':'Open doorway, missing glass.'},
      {'source':'school-glass-door','cell':None,'reason':'Glass was added but only four tables remained; replaced by exact room edit with six visible tables.'},
      {'source':'locations-fixes','cell':[1,1],'reason':'Tables absent despite stage 098; replaced with hall-cleared-winter.'},
      {'source':'group','cell':[0,1],'reason':'Old stage 260 shows fingers pointing to separate positions; not used.'},
      {'source':'mio-aya','cell':[1,0],'reason':'Scene 224 is at school cabinet, not the corridor; replaced with yuki-aya-mori lower left.'},
      {'source':'finale','cell':[1,0],'reason':'Letter scene in wrong location; do not use.'},
      {'source':'round11-first-scene-study','cell':[0,0],'reason':'Wrong cafe and autumn scenery in scene 260.'},
      {'source':'round11-first-scene-study','cell':[1,0],'reason':'Wrong exterior entrance in scene 175.'},
      {'source':'round11-first-scene-study','cell':[0,1],'reason':'Clock not nine in scene 137.'},
      {'source':'round11-first-scene-study','cell':[1,1],'reason':'Aya wearing wristwatch contrary to scene 098.'},
      {'source':'romance-and-teaching','cell':[1,1],'reason':'Illustrated board lacks verified position; use existing exact ko teaching artwork/board instructions.'}
      ]}
(HERE/'approved_panels.json').write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n')

# Labelled contact sheets for human review; labels are not part of individual art.
for folder,geometry,tile,pointsize in [('cg','300x170+4+8','5x',10),('plates','294x147+4+10','3x',11)]:
    files=sorted((HERE/folder).glob('*.webp'))
    run('montage','-label','%f',*files,'-font','DejaVu-Sans','-pointsize',pointsize,
        '-background','#29231f','-fill','#f8ebdf','-geometry',geometry,'-tile',tile,HERE/f'{folder}-overview.webp')
