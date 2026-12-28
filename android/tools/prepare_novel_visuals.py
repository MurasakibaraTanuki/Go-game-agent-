#!/usr/bin/env python3
"""Build native, offline visual assets from the pinned novel and concept commits.
Run from repository root with --story and --art pointing to their exported directories.
No source text is modified. Storyboard is a conservative editorial first pass.
"""
import argparse, collections, hashlib, json, re, shutil, subprocess
from pathlib import Path

HERE = Path(__file__).resolve().parents[1]
ROOT = HERE / 'assets/novel'
ART_COMMIT = '8d7eda3812c3b04c1a8dc480ff07312732ab0db5'
STORY_COMMIT = '6327896d341bfe17990bc1120140e04ee2bf016c'
# panel (column,row,columns,rows), or full image. Rejected open-plaza festival panels excluded.
BACKGROUNDS = {
    'school_rain': ('classroom-rain-corrected.png', None),
    'school_empty_spring': ('classroom-seasons-draft.png', (0,0,2,2)),
    'school_empty_winter': ('classroom-seasons-draft.png', (1,1,2,2)),
    'cafe_autumn': ('cafe-autumn-corrected.png', None),
    'cafe_empty_spring': ('cafe-seasons.png', (0,0,2,2)),
    'cafe_empty_winter': ('cafe-seasons.png', (1,1,2,2)),
    'hall_empty_autumn': ('tournament-lighting.png', (0,0,2,2)),
    'hall_active_rain': ('tournament-lighting.png', (1,0,2,2)),
    'hall_active_snow': ('tournament-lighting.png', (0,1,2,2)),
    'hall_empty_winter': ('tournament-lighting.png', (1,1,2,2)),
    'fair_market': ('festival-covered-market.png', None),
    'fair_tents_autumn': ('festival-tents-seasons.png', (0,0,2,1)),
    'fair_tents_winter': ('festival-tents-seasons.png', (1,0,2,1)),
    'laundry': ('festival-and-epilogues.png', (0,1,2,2)),
    'museum': ('festival-and-epilogues.png', (1,1,2,2)),
}
NAMES = {'rin':r'Рин', 'nana':r'Нан(?:а|ы|е|у|ой)', 'mio':r'Мио',
         'aya':r'А(?:я|и|е|ю|ей)', 'yuki':r'Юки', 'kei':r'К(?:эй|эя|эю|эем|эе)',
         'sota':r'Сот(?:а|ы|е|у|ой)', 'jun':r'Дзюн(?:а|у|ом|е)?', 'mori':r'Мори'}
ACTOR = {n:re.compile(r'(?<!\w)'+p+r'(?!\w)') for n,p in NAMES.items()}
# Match explicit action, not every mention of a name. No inference from choice/outcome.
FEELS = [('bashful',r'покрасн|смути[лв]|отв[её]л[а]? взгляд'),
         ('sad',r'заплак|сл[её]з|расстрои|поник|опустил[а]? глаза|груст'),
         ('annoyed',r'нахмур|разозл|сердит|сжал[а]? губ|раздраж'),
         ('happy',r'улыб|рассме|засме|усмех|хихик|обрад'),
         ('focused',r'задум|счита|рассчит|провер|сосредоточ|всматрив|наклонил[асься]* над доской|расставля|поставил[а]? (?:камень|чёрный|белый)|разбирал[а]? (?:партию|позицию|запись)|играл[а]? (?:белыми|чёрными)|изучал[а]?')]
# Explicit scene location overrides; unknown locations use a neutral unillustrated stage.
CAFE = set('017 018 019 020 025 041 042 043 044 045 050 051 052 053 060 063 064 065 110 112 120 121 123 124 126 134 137 139 140 157 158 159 160 161 166 169 265 266 267'.split())
HALL_EMPTY = {'098'}
OFFICE = {'284','288','289','290','294'}
FAIR = set(str(n).zfill(3) for n in range(230,236))
EARLY = set(str(n).zfill(3) for n in range(1,21)) | {'188','189','190','236','237'}
# The first five meetings use the original outfit; later meetings use the autumn
# wardrobe unless explicit outerwear or a winter fair justifies a coat.
FAIR_ACTORS = dict(zip(sorted(FAIR),['rin','nana','mio','aya','yuki','sota']))
ROUTE = {'02':'rin','03':'nana','04':'mio','05':'aya','08':'yuki'}
GESTURE = re.compile(r'показал[а]?|указал[а]?|протянул[а]?|объяснил[а]?|махнул[а]?')
COAT = re.compile(r'надел[а]? (?:сво[её] |свою )?(?:пальто|куртку)|застегнул[а]? (?:пальто|куртку)|молни[еяй] на куртке')
DEPART = re.compile(r'\b(?:уш[её]л|ушла|вышел|вышла|попрощал[асься]+|скрыл[асься]+)\b')

def dump(path,obj):
    path.write_text(json.dumps(obj,ensure_ascii=False,separators=(',',':'))+'\n',encoding='utf-8')

def img(inp,out,panel=None,alpha=False):
    out.parent.mkdir(parents=True,exist_ok=True)
    args=['magick',str(inp)]
    if panel:
        w,h=map(int,subprocess.check_output(['magick','identify','-format','%w %h',str(inp)],text=True).split())
        col,row,cols,rows=panel
        x0,x1=w*col//cols,w*(col+1)//cols
        y0,y1=h*row//rows,h*(row+1)//rows
        # Remove only panel boundary/seam.
        args += ['-crop',f'{x1-x0-4}x{y1-y0-4}+{x0+2}+{y0+2}','+repage']
    args += ['-define','webp:lossless=true','-define','webp:exact=true','-define','webp:method=6',str(out)] if alpha else ['-quality','92','-define','webp:method=6',str(out)]
    subprocess.run(args,check=True)

def paras(t): return re.split(r'\n\n+', t) if t else []
def chapter(scene): return Path(scene['source']).name[:2]
def variants(scene):
    yield 'text',scene['text']
    if scene.get('again'):yield 'again',scene['again']
    for i,e in enumerate(scene.get('eyes',[])):yield 'eyes:'+str(i),e['text']

def scene_bg(i,s):
    first=' '.join(paras(s['text'])[:2]).lower()
    if i in OFFICE:return None
    if i in FAIR:return 'fair_market'
    if i in HALL_EMPTY:return 'hall_empty_autumn'
    if i in {'265','266','267'}:return 'cafe_empty_winter'
    if i in CAFE or re.search(r'\b(?:в кафе|в углу кафе|входа в кафе|у стойки кафе|столик в кафе)\b',first):return 'cafe_autumn'
    if chapter(s)=='09':return 'hall_active_snow' if i in {'151','152','153','154','155','156','185','186','187','213','214','260','261'} else 'hall_active_rain'
    if i in {'165','162','172','292','293'}:return 'school_empty_winter'
    if i=='111':return 'hall_empty_winter'
    if i=='129':return 'hall_active_rain'
    if i=='291':return 'school_empty_winter'
    if i in {'123','124'}:return 'cafe_autumn' # Titles refer to future outings; these scenes begin in cafe.
    if re.search(r'\b(?:прачечной|музее)\b',first):return 'laundry' if 'прачечной' in first else 'museum'
    return 'school_rain'

def actor_actions(p):
    actions=[]
    for sid,pat in ACTOR.items():
        # Actor in narration, or named attribution after speech. Quoted mentions
        # alone do not put an absent person on stage.
        for m in pat.finditer(p):
            prefix=p[:m.start()]
            if prefix.count('«')>prefix.count('»'):continue
            tail=p[m.end():m.end()+85]
            before=prefix[-55:]
            action=re.match(r'\s+(?:(?:уже|снова|тоже|сама?|так и|вдруг|молча|только|не|наконец)\s+){0,3}[а-яё]{3,}',tail.lower())
            said=re.search(r'(?:сказал[а]?|спросил[а]?|ответил[а]?|попросил[а]?|объявил[а]?|предупредил[а]?|повторил[а]?|уточнил[а]?|начал[а]?|прошептал[а]?|кивнул[а]?)\s*$',before.lower())
            subject=m.group() in {'Рин','Нана','Мио','Ая','Юки','Кэй','Сота','Дзюн','Мори'} and not re.search(r'\b(?:у|с|к|о|об|от|для|за|про|без|перед|после|на|по|возле)\s*$',before.lower())
            if subject and (action or said):
                segment=re.split(r'[.!?](?:[»«]|\s|$)',tail,maxsplit=1)[0]
                actions.append((m.start(),sid,segment))
                break
    return sorted(actions)

def make_frames(i,s,t,chars,variant):
    bg=scene_bg(i,s)
    # Empty-room variant not used if passage describes actual play. Visitors in
    # an active background are ambient, never player stand-ins.
    initial=[]
    if i=='001':initial=['rin','sota']
    if i=='005':initial=['rin','kei']
    if i in {'024','027','028','029','032','033','035','036','037'}:initial=['rin']
    if i in {'047','052','053','057','058','123','124'}:initial=['nana']
    if i in {'064','067','068','071','072','073','074','075','078','079'}:initial=['mio']
    if i in {'082','084','085','086','087','088','093','094','095','096','097','117','280'}:initial=['aya']
    if i in {'127','128','132','135','136','137','281'}:initial=['yuki']
    if i in FAIR:initial=[FAIR_ACTORS[i]]
    if i=='235':initial=['sota','jun']
    if i in {'265','266','267'}:initial=['kei']
    if i=='291':initial=['sota']
    if i=='098':initial=['aya']
    cast=collections.OrderedDict((n,'focused' if i in {'001','005'} else 'neutral') for n in initial)
    last_actor=initial[-1] if len(initial)==1 else None
    ages={n:0 for n in initial}
    wardrobes={n:('winter' if i in FAIR else 'default' if i in EARLY else 'autumn') for n in chars}
    if i in {'278','291'}:wardrobes['sota']='winter'
    if i=='270':wardrobes['aya']='winter'
    gesture={}
    frames=[]
    for p in paras(t):
        # Keep the same wardrobe across a conversation. Only explicit coat
        # actions change it in the middle of a scene.
        moves=p.lower()
        if i not in {'265','266','267'} and re.search(r'(?:пересели|перебрались|заш[её]л|зашли|вернулись|пошли)\s+(?:обратно\s+)?в кафе',moves):
            bg='cafe_autumn'
        if re.search(r'(?:вернулись|пошли|вошли)\s+(?:обратно\s+)?в учебный зал',moves):bg='school_rain'
        if re.search(r'(?:вошли|зашли|пришли)\s+в турнирный зал',moves):bg='hall_active_rain'
        for n in list(cast):
            ages[n]=ages.get(n,0)+1
            if ages[n]>2:cast[n]='neutral'
        gesture.clear()
        actions=actor_actions(p)
        # Unambiguous pronoun in the next narration paragraph: only one visible
        # actor and matching gender. This is staging, not speaker interpretation.
        if not actions and len(cast)==1 and last_actor in cast:
            female=last_actor in {'rin','nana','mio','aya','yuki'}
            pronoun='Она' if female else 'Он'
            m=re.match(r'\s*'+pronoun+r'\s+([^.!?]+)',p)
            if m:actions=[(0,last_actor,m.group(1))]
        for _,n,segment in actions:
            if i in OFFICE:continue
            if DEPART.match(segment.strip()):
                cast.pop(n,None);ages.pop(n,None)
                if last_actor==n:last_actor=None
                continue
            emotion=next((k for k,pattern in FEELS if re.search(pattern,segment.lower())), 'neutral')
            if n=='mori' and emotion=='bashful':emotion='neutral'
            if COAT.search(segment.lower()):wardrobes[n]='winter'
            if re.search(r'снял[а]? (?:пальто|куртку)',segment.lower()):wardrobes[n]='default' if i in EARLY else 'autumn'
            cast[n]=emotion
            ages[n]=0
            last_actor=n
            # Keep existing slot stable across subsequent speech.
            gesture[n]=bool(GESTURE.search(segment.lower()))
        # No implied appearance in an office/phone-only scene.
        if i in OFFICE:cast.clear()
        while len(cast)>3:
            oldest=max(cast,key=lambda n:ages.get(n,0))
            cast.pop(oldest);ages.pop(oldest,None)
        figures=[]
        for n,e in cast.items():
            bodies=chars[n]['bodies']
            candidates=[b for b in bodies if bodies[b]['outfit']==wardrobes[n]]
            body=next((b for b in candidates if gesture.get(n) and bodies[b]['pose']=='gesture'),candidates[0])
            figures.append({'character':n,'head':e,'body':body})
        frames.append({'background':bg,'cast':figures})
    return frames

def build(story,art,root):
    root.mkdir(parents=True,exist_ok=True)
    source=story/'dist/Seventh_Board_Novel.json'
    d=json.loads(source.read_text(encoding='utf8'))
    shutil.copyfile(source,root/'story.json')
    m=json.loads((art/'sprites/manifest.json').read_text(encoding='utf8'))
    for n,ch in m['characters'].items():
        # Runtime uses only individual layers, not their duplicate assembled previews.
        ch.pop('source',None)
        for kind in ('heads','bodies'):
            for layer in ch[kind].values():
                old=layer['file'];new='sprites/'+str(Path(old).with_suffix('.webp'))
                img(art/'sprites'/old,root/new,alpha=True)
                layer['file']=new
    m={k:m[k] for k in ('schemaVersion','title','coordinateSystem','characters')}
    m['backgrounds']={}
    for id,(file,panel) in BACKGROUNDS.items():
        path='backgrounds/'+id+'.webp'
        img(art/'concepts/backgrounds'/file,root/path,panel)
        m['backgrounds'][id]={'file':path,'source':file,'panel':panel}
    avatars=json.loads((art/'avatars/avatars.json').read_text(encoding='utf8'))
    for a in avatars:
        a['file']='avatars/'+a['id']+'.webp'
        img(art/'avatars'/(a['id']+'.png'),root/a['file'],alpha=True)
    m['avatars']=avatars
    m['artCommit']=ART_COMMIT
    dump(root/'manifest.json',m)
    cues={'schemaVersion':1,'storyCommit':STORY_COMMIT,'storyVersion':d['version'],
          'storySha256':hashlib.sha256(source.read_bytes()).hexdigest(),'scenes':{}}
    for i,s in d['scenes'].items():
        cues['scenes'][i]={v:make_frames(i,s,t,m['characters'],v) for v,t in variants(s)}
    dump(root/'cues.json',cues)

if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--story',type=Path,required=True);p.add_argument('--art',type=Path,required=True);p.add_argument('--output',type=Path,default=ROOT)
    a=p.parse_args();build(a.story,a.art,a.output)
