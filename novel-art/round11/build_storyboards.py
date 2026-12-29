#!/usr/bin/env python3
"""Build static scene storyboards, not Android assets. Requires ImageMagick 6.
The author version is pinned; scene plans are stored as review data and never
read by the app. Scenes are illustrated by composed existing art or new CGs.
"""
import argparse, collections, hashlib, json, os, re, shutil, subprocess
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[1]
ASSETS=ROOT/'android/assets/novel'
MANIFEST=json.load(open(ASSETS/'manifest.json'))
CUES=json.load(open(ASSETS/'cues.json'))['scenes']
AUTHOR='fbbf0ee343ee33488c0aab73f59375fe55ea6a93'
SOURCE='docs/story/novel/dist/Seventh_Board_Novel.json'
W,H=768,432
CHARS={'rin':r'\bРин\b','nana':r'\bНан[ауыое]\b','mio':r'\bМио\b','aya':r'\bА[яиюе]\b','yuki':r'\bЮки\b','kei':r'\bКэ[йяюе]\b','sota':r'\bСот[аыеуой]+\b','jun':r'\bДзюн\w*\b','mori':r'\bМори\b'}
# Correct current 2.19 setting, not old cue indices. Other shots are guided by
# author stage, existing art and old 2.15 cue candidates, not paragraph sync.
BGS={
'001':'school_rain','006':'school_autumn','008':'school_review','020':'school_autumn',
'040':'school_closing_autumn','046':'school_review','047':'school_review','048':'school_review',
'060':'cafe_after_close','067':'school_review','068':'school_review','069':'corridor_autumn',
'070':'cafe_after_close','079':'school_review','098':'hall_cleared_winter','106':'school_autumn',
'110':'cafe_winter','123':'cafe_after_close','124':'cafe_after_close','126':'cafe_window_autumn',
'128':'cafe_window_autumn','134':'cafe_window_winter','135':'cafe_window_winter','137':'cafe_window_9pm',
'139':'cafe_window_late','140':'cafe_window_winter','141':'hall_pair_autumn','142':'hall_pair_autumn',
'152':'hall_pair_empty_night','153':'hall_pair_winter','157':'cafe_winter','163':'school_winter',
'164':'school_winter','165':'school_empty_winter','172':'school_seventh_close_corrected','175':'school_half_lit',
'206':'school_review','207':'school_winter','224':'school_half_lit','225':'school_half_lit','226':'school_half_lit',
'230':'fair_puzzle_booth','231':'fair_market_day','232':'fair_chestnut_booth','233':'fair_market_day',
'234':'fair_market_booth','235':'fair_market_day','245':'office_old','258':'cafe_winter','259':'cafe_winter','260':'hall_pair_winter','261':'cafe_winter',
'265':'cafe_winter_day','266':'cafe_winter_day','267':'cafe_winter_day','268':'school_half_lit',
'269':'corridor','270':'corridor','271':'corridor','272':'hall_pair_winter','273':'hall_pair_winter',
'274':'hall_pair_winter','275':'hall_pair_winter','276':'hall_pair_winter','277':'hall_pair_winter',
'278':'corridor','279':'hall_pair_empty_night','280':'corridor','284':'office_old',
'285':'school_winter','286':'school_winter','287':'school_winter','288':'office_old','289':'office_old',
'290':'office_old','291':'entry_winter','292':'school_saved','293':'school_half_lit','294':'office_new','295':'school_half_lit',
}
# New backgrounds explicitly named separately in art branch. Existing textures
# are still sourced from the accepted previous chapter without editing Android.
BG_REPLACE={'school_seventh_close':'school_seventh_close_corrected','hall_table_close':'hall_table_close_corrected',
'school_closed_inside':'school_closed_inside_corrected','hall_cleared':'hall_cleared_winter',
'school_winter':'school_winter_corrected','school_empty_winter':'school_empty_winter_corrected',
'school_closing':'school_closing_corrected','school_half_lit':'school_half_lit_corrected'}
FIXED_CAST={
'001':['sota','rin','mori'],'002':['rin','sota','nana','yuki','mio','aya'],'006':['mori','rin','nana','mio','aya','yuki','kei','sota','jun'],
'007':['jun','aya','mio','mori'],'008':['jun','aya','kei','rin','mio','nana'],
'020':['rin','nana','mio','aya','yuki'],'060':['nana'],'110':['mori','aya','kei'],
'128':['yuki'],'137':[],'141':['mori','rin','nana','mio','aya','yuki','kei','sota','jun'],
'142':['yuki','mori'],'143':['rin','mori'],'144':['rin'],'145':['rin'],
'147':['aya','sota','nana','mio','jun','mori'],'148':['jun','mio','mori'],
'149':[],'150':[],'152':['mori'],'153':['mio','jun','mori'],'157':['rin','nana','mio','aya','yuki','kei','sota','jun','mori'],
'162':['rin','nana','mio','aya','yuki','kei','sota','jun','mori'],'172':[],
'175':['mori'],'176':['yuki','mori'],'177':['yuki','mori'],
'182':[],'183':[],'184':[],'206':['nana','sota','jun','mio','rin','mori'],
'207':['mori','rin','nana','mio','aya','yuki','kei','sota','jun'],
'211':['mori'],'212':[],'224':['aya'],'258':[],'259':[],'260':['mio','jun'],'261':[],
'265':['kei'],'266':['kei'],'267':['kei'],'268':['aya'],'275':['aya','mori','rin','nana','mio','yuki','kei','sota','jun'],
'280':['aya','mori'],'284':[],'285':['mori'],'286':['jun'],'287':['jun'],'288':[],'289':[],'290':[],
'291':['sota'],'292':['mori'],'293':['sota'],'294':[],'295':['aya']}
# Conditions in these scenes determine some cast. No fixed portrait of player.
VARIABLE={'142':'hero watches, substitute Yuki','143':'partner 014 Sota / 015 Kei, Rin partner Nana / Aya',
'148':'resolve actual second-round pairing','149':'resolve four players from pairing','150':'resolve four players from pairing',
'154':'resolve player partner','155':'resolve player partner','182':'resolve opposing pair','183':'resolve opposing pair',
'184':'resolve four actual players','211':'resolve actual paired players','212':'resolve actual paired players',
'176':'resolve previous pair','177':'resolve previous pair','258':'014 Sota / 015 Kei','259':'014 Sota / 015 Kei',
'260':'resolve actual four participants','261':'014 Sota / 015 Kei','291':'163/164/165 and actual qualifiers; see routes'}
PROPS=[
('red_envelope',r'красн\w* конверт'),('pink_pen',r'розов\w* ручк'),('earrings',r'сер[её]г|серьг'),('cookie_jar',r'банк\w* печень'),('four_glasses',r'четыр[её] стакан'),
('phone',r'телефон|смартфон|переписк'),('seven_memberships',r'рамк\w*.*абонемент'),('ticket',r'билет'),
('digital_clock',r'часы|часов|часам'),('envelopes',r'конверт|письм'),('registration_form',r'бланк|анкет|заявк|подпис|договор|таблиц|расписани'),
('table_sign',r'табличк'),('journal',r'журнал'),('problem_book',r'задачник|тетрад|страниц|диаграмм'),('bird_grumpy',r'птиц|клюв'),
('crumpled_paper',r'скомкан|мн[её]т|смят'),('keys',r'ключ'),('tea_cup',r'чашк|чай|чая|чаем'),('bowls',r'чаш[аиуеой]+|камн'),
]
# Art IDs in source assets and CG crops are kept in approved_panels.json,
# along with rejection notes for generated panels not accepted.
def cmd(args):
 subprocess.run([str(a) for a in args],check=True,stdout=subprocess.DEVNULL,stderr=subprocess.PIPE)
def fit(src,out,w=W,h=H):
 cmd(['convert',src,'-resize',f'{w}x{h}','-gravity','center','-background','#17181e','-extent',f'{w}x{h}',out])
def info(path):
 return tuple(map(int,subprocess.check_output(['identify','-format','%w %h',str(path)]).split()))
def scene_people(stage):
 return [k for k,p in CHARS.items() if re.search(p,stage,re.I)]
def unique(a):
 return list(dict.fromkeys(a))
def select_frames(sid,stage):
 old=CUES.get(sid,{}).get('text',[])
 first=re.split(r'\b[Пп]отом\b|Крупно:|В конце',stage,1)[0]
 named=set(scene_people(first))
 wanted=BGS.get(sid)
 def score(t):
  i,f=t;n={a['character'] for a in f.get('cast',[])}
  val=3*len(n&named)-1.6*len(n-named)
  if named: val+=1 if n else -3
  if wanted and f['background']==wanted: val+=6
  if i>0 and not n:val-=.5
  if f['background'].startswith('school_yuki_private') and sid=='128':val-=100
  return val-.015*i
 ix,frame=max(enumerate(old),key=score) if old else (None,{'background':'school_half_lit','cast':[]})
 bg=BGS.get(sid,frame['background'])
 bg=BG_REPLACE.get(bg,bg)
 fixed=FIXED_CAST.get(sid)
 # Existing cast is a useful visual candidate, not verified stage order; only
 # actors named in the stage are added, not inferred conditional players.
 oldcast={x['character']:x for x in frame.get('cast',[])}
 if fixed is None:
  fixed=[x['character'] for x in frame.get('cast',[]) if not named or x['character'] in named]
  if not fixed and named:
   fixed=[k for k in scene_people(first) if k in MANIFEST['characters']][:3]
 if not fixed and sid not in FIXED_CAST and named:fixed=list(named)[:3]
 actors=[]
 for k in fixed:
  ch=MANIFEST['characters'][k]
  a=dict(oldcast.get(k,{'character':k,'head':'neutral','body':next(iter(ch['bodies']))}))
  if sid in ('006','157','207','275') and k not in oldcast:a['head']='focused'
  if sid=='295':a['head']='sad';a['body']='default-planner'
  if sid in ('286','287') and k=='jun':a.update(head='focused',body='default-book')
  if sid in ('224','225','226') and k=='aya':a.update(head='focused',body='default-gesture')
  if sid=='265' and k=='kei':a.update(pose='kei_seated_back',stageX=.35,stageHeight=.45,floorY=.76)
  if sid=='291' and k=='sota':a.update(pose='sota_door',stageX=.70,stageHeight=.80,floorY=.97)
  if sid=='206' and k=='nana':a.update(pose='nana_pointing_no_earrings',stageX=.66,stageHeight=.56,floorY=.87)
  if sid=='128':a.pop('pose',None);a.pop('stageX',None);a.pop('stageHeight',None);a.pop('floorY',None)
  actors.append(a)
 # visual location transitions only, never use conditional cast from 2.15.
 extra=[]
 for f in old:
  bb=BG_REPLACE.get(f['background'],f['background'])
  if bb==bg or bb in [e['background'] for e in extra]:continue
  if sid in ('128','137','175','260','266','267','285','286','287','291','295'):continue
  extra.append({'background':bb,'cast':[dict(a) for a in f.get('cast',[])],'oldCueCandidate':True})
 if sid=='137':
  extra=[{'background':'school_review','cast':[{'character':k,'head':'focused','body':next(iter(MANIFEST['characters'][k]['bodies']))} for k in ('yuki','rin','kei')],'oldCueCandidate':False},
      {'background':'cafe_window_winter','cast':[{'character':'yuki','head':'neutral','body':'winter-bag' if 'winter-bag' in MANIFEST['characters']['yuki']['bodies'] else next(iter(MANIFEST['characters']['yuki']['bodies']))}],'oldCueCandidate':False},
      {'background':'corridor','cast':[{'character':'yuki','head':'neutral','body':next(iter(MANIFEST['characters']['yuki']['bodies']))}],'oldCueCandidate':False}]
 if sid=='293' and not any(e['background']=='station_winter_night' for e in extra):
  extra.insert(0,{'background':'station_winter_night','cast':[],'oldCueCandidate':False})
 return {'background':bg,'cast':actors,'oldCueIndex':ix},extra
def get_props(stage):
 close=re.search('Крупно:',stage)
 focus=stage[close.start():] if close else stage
 matches=[(m.start(),p) for p,rx in PROPS if (m:=re.search(rx, focus,re.I))]
 found=unique([p for _,p in sorted(matches)])[:3]
 if 'red_envelope' in found and 'envelopes' in found:found.remove('envelopes')
 return found
def conditions(s):
 out=[]
 for n,item in enumerate(s.get('historyInserts',[])):
  vals={k:v for k,v in item.items() if k not in ('text','voices')}
  vals['index']=n;vals['visualStatus']='conditional_direction_pending'
  out.append(vals)
 return out
def sprite(a,cache):
 if 'pose' in a and a['pose'] in MANIFEST['poses']:
  return ASSETS/MANIFEST['poses'][a['pose']]['file']
 key='-'.join([a['character'],a['head'],a['body']]); out=cache/(key+'.png')
 if out.exists():return out
 c=MANIFEST['characters'][a['character']];b=c['bodies'][a['body']];h=c['heads'][a['head']]
 x,y=b['position'];hx,hy=b['headAnchor'];ax,ay=h['anchor']
 cmd(['convert','-size','512x800','xc:none',ASSETS/b['file'],'-geometry',f'+{x}+{y}','-composite',ASSETS/h['file'],'-geometry',f'+{hx-ax}+{hy-ay}','-composite','-trim','+repage',out])
 return out
def bgfile(bg):
 if bg in MANIFEST['backgrounds']:return ASSETS/MANIFEST['backgrounds'][bg]['file']
 f=HERE/'plates'/f'{bg}.webp'
 if not f.exists():raise FileNotFoundError(f)
 return f
def render(frame,out,cache):
 if 'cg' in frame:fit(HERE/frame['cg'],out);return
 src=bgfile(frame['background'])
 # Preserve full room width, even when art is 2:1. Background scale and
 # character layout are for storyboard review, not a runtime stage contract.
 sw,sh=info(src);ratio=min(W/sw,H/sh);bw,bh=round(sw*ratio),round(sh*ratio);top=(H-bh)//2
 args=['convert',src,'-resize',f'{W}x{H}','-gravity','center','-background','#18171c','-extent',f'{W}x{H}','-gravity','northwest']
 cast=frame['cast'];n=len(cast)
 for i,a in enumerate(cast):
  p=sprite(a,cache);pw,ph=info(p)
  if n>5:height=int(bh*.68);center=.07+.86*(i/(n-1));floor=.97
  elif n>3:height=int(bh*.77);center=.12+.76*(i/(n-1));floor=.96
  else:height=int(bh*(.81 if n==3 else .9));center=(i+.5)/n if n>1 else .64;floor=.99
  if 'stageHeight' in a:height=round(bh*a['stageHeight']);center=a.get('stageX',center);floor=a.get('floorY',floor)
  # Small groups on a clean VN stage; full sprites intentionally foreground.
  width=max(1,round(pw*height/ph));x=round(W*center-width/2);y=round(top+bh*floor-height)
  args+=['(',p,'-resize',f'x{height}',')','-geometry',f'{x:+d}{y:+d}','-composite']
 args += ['-quality','86',out];cmd(args)
def detail(props,out):
 args=['convert','-size',f'{W}x{H}','gradient:#57402d-#211c19','-gravity','northwest']
 n=len(props)
 for i,p in enumerate(props):
  file=HERE/'props'/('pink_pen_capped.webp' if p=='pink_pen' else p+'.webp')
  if not file.exists():
   if p in ('red_envelope','pink_pen_uncapped','pink_pen'):
    raise FileNotFoundError(file)
   file=ASSETS/MANIFEST['props'][p]['file']
  pw,ph=info(file);space=W/n;ratio=min(space*.80/pw,H*.70/ph)
  w,h=round(pw*ratio),round(ph*ratio); x=round(space*(i+.5)-w/2);y=round(H/2-h/2)
  args+=['(',file,'-resize',f'{w}x{h}',')','-geometry',f'+{x}+{y}','-composite']
 args+=['-quality','86',out];cmd(args)
def main():
 parser=argparse.ArgumentParser();parser.add_argument('--story',type=Path); parser.add_argument('--jobs',type=int,default=6);args=parser.parse_args()
 author_bytes=subprocess.check_output(['git','show',f'{AUTHOR}:{SOURCE}'],cwd=ROOT)
 if args.story and json.loads(args.story.read_bytes())!=json.loads(author_bytes):
  raise ValueError('Provided story differs from pinned author commit')
 story=json.loads(author_bytes)
 assert story['version']=='2.19-draft' and len(story['scenes'])==295
 approved=json.load(open(HERE/'approved_panels.json'))
 cg=approved['sceneCG']; conditional=approved.get('conditionalCG',{})
 # Clear only generated output subdirectories, preserving original sheets.
 cache=HERE/'_rendercache';cache.mkdir(exist_ok=True)
 frames=HERE/'frames';frames.mkdir(exist_ok=True)
 plan=[];tasks=[]
 for sid,s in story['scenes'].items():
  stage=s['stage'];primary,extra=select_frames(sid,stage);props=get_props(stage);shots=[]
  if sid in ('141','152','153','156','272'):props=['red_envelope']+[p for p in props if p not in ('red_envelope','envelopes')]
  if sid in ('034','263'):props=['pink_pen_uncapped']+[p for p in props if p not in ('pink_pen_uncapped','pink_pen')]
  if sid=='034':props.insert(1,'pink_pen')
  props=props[:3]
  def shot(role,f):
   i=len(shots)+1;name=f'{sid}-{i:02d}';f={**f,'role':role,'panelId':name};shots.append(f);tasks.append((name,f))
  if sid=='175':
   if sid in conditional:
    item=conditional[sid];shot('conditional_prologue_cg',{'cg':item['file'],'quality':item['quality'],'forbids':['041'],'position':'before'})
   else:
    shot('conditional_prologue',{'background':'cafe_winter','cast':[{'character':'sota','head':'focused','body':'winter-bag'}],'forbids':['041'],'position':'before'})
  shot('key_layered_review',primary)
  if sid in cg:shot('cg_candidate',{'cg':cg[sid]['file'],'quality':cg[sid]['quality'],'note':cg[sid]['note']})
  # One distinct location-transition shot per background, up to three; legacy
  # candidate transitions are clearly marked rather than called final.
  for x in extra[:3]:shot('location_candidate',x)
  if props and ('Крупно' in stage or 'крупно' in stage or 'red_envelope' in props or 'pink_pen' in props or 'pink_pen_uncapped' in props):shot('prop_study',{'props':props})
  if sid in ('258','259','260','261'):
   for k,req in [('sota','014'),('kei','015')]:
    ch=MANIFEST['characters'][k]
    cast=[{'character':k,'head':'focused','body':next(iter(ch['bodies']))}]
    if sid=='260':cast=primary['cast']+cast
    shot('conditional_cast',{'background': 'hall_pair_winter' if sid=='260' else 'cafe_winter','cast':cast,'requires':[req]})
  if sid=='291':
   for route,bg,req,forbid in [('163','school_saved',['163'],[]),('164','school_closed_door',['164'],['203']),('164-203','school_closed_inside_corrected',['164','203'],[]),('165','cafe_winter',['165'],[]),('165','school_dance',['165'],[])]:
    shot('conditional_route',{'background':bg,'cast':[],'route':route,'requires':req,'forbids':forbid})
    if route in approved.get('januaryCG',{}) and bg!='school_dance':
     item=approved['januaryCG'][route]
     shot('conditional_route_cg',{'cg':item['file'],'quality':item['quality'],'route':route,'requires':req,'forbids':forbid,'note':item['note']})
  plan.append({'id':sid,'title':s['title'],'source':s.get('source'),'stage':stage,'shots':shots,'props':props,'conditions':conditions(s),
    'visualNotes':({'175':'Door prologue only without 041. Main beat in school with Mori.',
    '260':'Mio and Jun show SAME place. Hero and partner each different; board is illustrative, not a playable position.',
    '291':'Show only the chosen January outcome; verify actual members of private group.'}.get(sid)),
    'variableCast':VARIABLE.get(sid),'status':'review_storyboard_not_final'})
 # Cache all sprites sequentially to avoid simultaneous creation.
 for _,f in tasks:
  for a in f.get('cast',[]):sprite(a,cache)
 def one(task):
  name,f=task;out=frames/f'{name}.webp'
  if 'props' in f:detail(f['props'],out)
  else:render(f,out,cache)
  return out
 with ThreadPoolExecutor(max_workers=args.jobs) as ex:list(ex.map(one,tasks))
 # Archive every key/secondary/conditional shot as full-size panel atlas.
 # No loss of content except documented lossy WebP encoding.
 sheets=HERE/'boards';sheets.mkdir(exist_ok=True)
 for f in sheets.glob('sheet-*.webp'):f.unlink()
 lookup={x['panelId']:x for s in plan for x in s['shots']}
 for i in range(0,len(tasks),12):
  chunk=tasks[i:i+12];idx=i//12+1;file=f'boards/sheet-{idx:03}.webp'
  paths=[frames/f'{name}.webp' for name,_ in chunk];paths+=['null:']*(12-len(paths))
  cmd(['montage',*paths,'-tile','3x4','-geometry',f'{W}x{H}+0+0','-background','#18171c','-quality','89',HERE/file])
  for j,(name,_) in enumerate(chunk):lookup[name]['sheet']=file;lookup[name]['cell']=[j%3,j//3];lookup[name]['size']=[W,H]
 data={'title':story['title'],'storyVersion':story['version'],'authorCommit':AUTHOR,'sceneCount':len(plan),'shotCount':len(tasks),
    'sourceSha256':hashlib.sha256(json.dumps(story,ensure_ascii=False,sort_keys=True).encode()).hexdigest(),
    'sheetGeometry':{'columns':3,'rows':4,'width':W,'height':H},'scenes':plan}
 (HERE/'scene-plan.json').write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n')
 print(f'{len(plan)} scenes, {len(tasks)} panels, {len(list(sheets.glob("sheet-*.webp")))} sheets, {sum(len(s["conditions"]) for s in plan)} condition inserts')
if __name__=='__main__':main()
