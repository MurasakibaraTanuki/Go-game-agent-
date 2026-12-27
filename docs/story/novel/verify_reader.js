/* CPU-only logic smoke test. A real Android/browser UI test remains separate. */
const fs=require('fs'),vm=require('vm'),path=require('path'),assert=require('assert');
const src=fs.readFileSync(path.join(__dirname,'dist','Seventh_Board_Novel.html'),'utf8').match(/<script>([\s\S]*?)<\/script>/)[1];
const data=JSON.parse(fs.readFileSync(path.join(__dirname,'dist','Seventh_Board_Novel.json')));
const KEY='seventh-board-book-v2.6',SCHOOL=['163','164','165'];
class El{
 constructor(tag){this.tag=tag;this.children=[];this.textContent='';this.disabled=false}
 append(...v){this.children.push(...v)}
 replaceChildren(...v){this.children=v}
 setAttribute(){}
}
function reader(){
 const els={},store={};
 const context={console,Math,JSON,Set,window:{scrollTo(){}},confirm:()=>true,document:{createElement:t=>new El(t),getElementById:id=>els[id]??(els[id]=new El(id))},localStorage:{getItem:k=>store[k],setItem:(k,v)=>{store[k]=v}}};
 vm.createContext(context);vm.runInContext(src,context);
 const run=code=>vm.runInContext(code,context);
 assert.equal(run('view'),null);
 return {els,store,run,open(h){run('history='+JSON.stringify(h)+';render()')},setSeed(n){run('seed='+n)},go(x){run('go('+JSON.stringify(x)+')')},options:()=>run('currentChoices(book.scenes[history.at(-1)])'),cup:()=>run('cupState(new Set(history))')};
}
const paragraphs=t=>t.split(/\n\s*\n/);
const shown=(r,t)=>paragraphs(t).every(p=>r.els.story.children.some(e=>e.textContent===p));
function checkScene(r,id){
 const seen=r.run('history');
 for(const x of data.scenes[id].historyInserts||[]){
  const on=r.run('applies('+JSON.stringify(x)+',new Set(history),cupState(new Set(history)))');
  assert.equal(shown(r,x.text),on,id+' context mismatch: '+x.when+' | '+seen.join(' '));
 }
}
/* 1. Every personal ending under every school outcome. */
let total=0;
const FLAGS=new Set(SCHOOL);for(const s of Object.values(data.scenes))for(const c of s.choices)for(const x of [c.ifVisited,...c.requires,...c.forbids])if(x)FLAGS.add(x);
/* Branches that cannot reach the ending are remembered by scene and relevant history. */
function route(end,closure,h,banned,dead=new Set()){
 const id=h.at(-1),state=id+'|'+[...new Set(h)].filter(x=>FLAGS.has(x)).sort().join();if(dead.has(state))return null;
 if(id===end)return h.includes(closure)?h:null;
 for(const c of data.scenes[id].choices){
  if(!c.requires.every(x=>h.includes(x))||c.forbids.some(x=>h.includes(x))||(c.place&&c.place===banned))continue;
  const x=c.ifVisited&&!h.includes(c.ifVisited)?c.otherwise:c.to;
  if(SCHOOL.includes(x)&&x!==closure)continue;
  const z=route(end,closure,[...h,x],banned,dead);if(z)return z;
 }
 dead.add(state);return null;
}
for(const end of data.stats.terminalScenes)for(const closure of SCHOOL)for(let seed=1;seed<=3;seed++){
 const r=reader();r.setSeed(seed*977);
 let h=route(end,closure,['001'],'in');assert(h,closure+' '+end);
 for(let i=1;i<h.length;i++){
  if(!r.options().some(o=>o.to===h[i])){h=route(end,closure,h.slice(0,i),'out');assert(h)}
  assert(r.options().some(o=>o.to===h[i]),h.slice(0,i+1).join(' '));
  r.go(h[i]);checkScene(r,h[i]);
  if(h[i]==='162'){assert(r.els.story.children.some(x=>x.className==='scores'));assert.equal(new Set(r.cup().invited).size,4)}
  if(h[i]==='164')for(const x of data.scenes['164'].sportReactions)assert(shown(r,r.cup().invited.includes(x.person)?x.invited:x.notInvited));
 }
 assert.equal(r.els.scene.textContent.split(' ')[1],end);
 assert.equal(r.options().length,0);
 assert.equal(JSON.parse(r.store[KEY]).history.at(-1),end);
 r.els.back.onclick();assert.notEqual(r.run('history.at(-1)'),end);
 total++;
}
/* 2. Every cup result with both partners: one partner reaction, the right point, a later echo. */
const ROUNDS=[
 {before:'143',win:['179','144'],loss:['145','180','181'],why:['209','210'],next:'146',echo:'147',opponents:{'014':'Рин Нана','015':'Рин Ая'}},
 {before:'148',win:['182','149'],loss:['150','183','184'],why:['211','212'],next:'151',echo:'152',opponents:{'014':'Кэй Ая','015':'Сота Нана'}},
 ...(data.scenes['187']?[{before:'153',win:['185','154'],loss:['155','186','187'],why:['213','214'],next:'156',echo:null,opponents:{'014':'Мио Дзюн','015':'Мио Дзюн'}}]:[])];
let cupChecks=0;
for(const partner of ['014','015']){
 let prefix=['001',partner,'141'];
 ROUNDS.forEach((round,n)=>{
  const before=[...prefix,...(n?[['147'],['152']][n-1]:[]),round.before];
  const uncounted=round.loss[2];
  for(const steps of [...round.win,...round.loss.slice(0,2)].map(x=>[x]).concat(round.why.map(x=>[uncounted,x]))){
   const out=steps.at(-1),r=reader();r.open(before);const had=r.cup().points[0];
   if(steps.length===2){r.open([...before,uncounted]);checkScene(r,uncounted);assert.equal(r.options().map(o=>o.to).join(),round.why.join())}
   r.open([...before,...steps]);checkScene(r,out);assert.equal(r.options().map(o=>o.to).join(),round.next);
   const reactions=(data.scenes[out].historyInserts||[]).filter(x=>shown(r,x.text));
   assert(reactions.length>=1,out+' has no reaction for '+partner);
   r.open([...before,...steps,round.next]);
   const cup=r.cup();assert.equal(cup.points[0]-had,round.win.includes(out)?1:0,out+' point');
   const match=cup.rounds[n].find(m=>m.includes(0));
   assert.equal(cup.teams[match.find(x=>x!==0)].join(' '),round.opponents[partner]);
   if(round.echo){r.open([...before,...steps,round.next,round.echo]);assert((data.scenes[round.echo].historyInserts||[]).some(x=>[...(x.requires||[]),...(x.any||[])].some(y=>steps.includes(y))&&shown(r,x.text)),out+' has no echo for '+partner)}
   cupChecks++;
  }
  prefix=[...before,round.win[1],round.next];
 });
}
/* 3. Random full walks: conditions that depend on who left, who was invited and who won. */
const TALK=['216','217','219','220','222','223','225','226','228','229'];
const RANDOM=Number(process.env.NOVEL_WALKS||3000);const hits=new Map(),ALL=[];
for(const [id,s] of Object.entries(data.scenes))for(const [i,x] of (s.historyInserts||[]).entries())if(!x.club&&!x.gift&&!x.card)ALL.push(id+'#'+i);
let left=0,placed={yes:0,no:0,wait:0,absent:0};
{
 let z=20261227;const rnd=n=>{z=(Math.imul(z,1664525)+1013904223)>>>0;return Math.floor(z/4294967296*n)};
 const r=reader();
 for(let k=0;k<RANDOM;k++){
  r.setSeed(Math.imul(k+1,2654435761)>>>0);const h=['001'];r.run("history=['001']");
  for(;;){
   const id=h.at(-1),s=data.scenes[id],seen=new Set(h);
   const on=r.run('(()=>{const s=book.scenes['+JSON.stringify(id)+'],seen=new Set(history),cup=cupState(seen);return (s.historyInserts||[]).map(x=>applies(x,seen,cup))})()');
   on.forEach((v,i)=>{if(v)hits.set(id+'#'+i,(hits.get(id+'#'+i)||0)+1)});
   const texts=(s.historyInserts||[]).filter((x,i)=>on[i]);
   if(id==='162'){
    assert.equal(texts.filter(x=>x.cup.won||x.cup.lost).length,1,'162 result '+h.join(' '));
    assert.equal(texts.filter(x=>(x.cup.in||x.cup.out)&&![...(x.cup.in||[]),...(x.cup.out||[])].includes('Я')).length,1,'162 list '+h.join(' '));
   }
   if(id==='162')assert.equal(texts.filter(x=>x.cup.draw).length,1,'162 draw '+h.join(' '));
   if(id==='156')assert.equal(texts.filter(x=>x.cup&&(x.cup.champ||x.cup.share)).length,1,'156 winner '+h.join(' '));
   if(id==='152')assert.equal(texts.filter(x=>x.cup&&x.cup.mine!==undefined).length,seen.has('142')||seen.has('176')?0:1,'152 stake '+h.join(' '));
   if(id==='152'){const pair=['036','052','076','096','135'].some(x=>seen.has(x));assert.equal(TALK.filter(x=>seen.has(x)).length,pair?1:0,'transfer talk '+h.join(' '))}
   if(id==='203')assert.equal(texts.length,1);
   if(id==='204')assert.equal(texts.length,1);
   if(id==='055')assert.equal(texts.length,1);
   if(id==='112'&&seen.has('164')){
    const place=texts.filter(x=>[...(x.requires||[])].some(y=>['203','204','164'].includes(y)));assert.equal(place.length,1,'112 place '+h.join(' '));
    placed[seen.has('203')?'yes':seen.has('204')?'no':seen.has('153')?'wait':'absent']++;
   }
   if(id==='205'){left++;const end=h.slice(h.findIndex(x=>SCHOOL.includes(x))+1,-1);assert(end.every(x=>x==='203'||x==='204'),'Rin has left, but: '+end.join(' '))}
   const o=r.options();if(!o.length)break;
   const next=o[rnd(o.length)].to;h.push(next);r.run('history.push('+JSON.stringify(next)+')');
  }
 }
}
/* 4. Training, the fair, problems and gifts. */
{
 const FAIR=Object.keys(data.fair.companions),r=reader(),text=()=>r.els.story.children.filter(e=>e.tag==='p').map(e=>e.textContent);
 let games=0;const talked=new Set(),met=new Set(),PATHS=['014','015','122'];
 for(let seed=1;seed<=300;seed++){
  r.setSeed(Math.imul(seed,2654435761)>>>0);r.run('play=emptyPlay();view=null');
  data.club.evenings.forEach((e,i)=>{
   const id=e.end?'112':e.scenes[seed%e.scenes.length],h=['001',PATHS[seed%3],...Array(i).fill('002'),id];r.open(h);
   assert.equal(r.run('eveningOf('+JSON.stringify(id)+').week'),e.week);
   r.run("view={step:'list',week:"+e.week+'};render()');
   const o=JSON.parse(r.run('JSON.stringify((()=>{const o=opponentsFor('+e.week+');return [...o.members,...o.guests].map(p=>p.id)})())'));
   assert(o.length>=2,'nobody to play in week '+e.week);assert.equal(new Set(o).size,o.length);
   for(const who of o){
    met.add(who);const p=data.club.people.find(x=>x.id===who),outs=p.kind==='member'?['win+','win','loss','loss+','stop']:['win','loss','stop'];
    for(let n=0;n<2;n++){
     r.run('startGame('+JSON.stringify(who)+','+e.week+')');assert(text().join('').length>5);
     r.run('endGame('+JSON.stringify(outs[(seed+n+i)%outs.length])+')');assert(text().length>=2);games++;
     const talk=r.run('view.talk');if(n)assert.equal(talk,'','second talk on one evening');
     if(talk){assert(p.texts.talk.includes(talk));talked.add(who+p.texts.talk.indexOf(talk))}
    }
    if(seed===1){r.run("view={step:'list',week:"+e.week+'}');const again=JSON.parse(r.run('JSON.stringify(opponentsFor('+e.week+').guests.map(p=>p.id))'));assert(p.kind==='member'||again.includes(who),'visitor left after one game')}
   }
  });
  const kept=r.run('play.games.length');r.run('view=null');r.els.back.onclick();assert(r.run('play.games.length')<kept,'going back keeps later games');
 }
 for(const p of data.club.people){assert(met.has(p.id),p.id+' never comes');p.texts.talk.forEach((_,i)=>assert(talked.has(p.id+i),p.id+' talk '+(i+1)+' is never told'))}
 for(const [flag,week,who] of [['113',11,'rin'],['205',13,'rin'],['103',9,'kei'],['229',11,'yuki']]){r.open(['001',flag,'112']);assert(!JSON.parse(r.run('JSON.stringify(opponentsFor('+week+').members.map(p=>p.id))')).includes(who),who+' after '+flag)}
 for(const id of FAIR){
  r.run('play=emptyPlay()');r.open(['001',id]);r.run("view={step:'fair',fair:true};render()");assert.equal(r.run('tokens()'),0);
  for(const t of data.problems){
   r.run('openTask('+JSON.stringify(t.id)+','+(t.place==='fair')+')');
   for(const p of Object.keys(t.replies)){r.run('tryPoint('+p+')');assert.equal(r.run('view.state'),'wrong');assert.equal(r.run('view.board['+t.replies[p]+']'),'W');r.run("view={...view,state:'open'}")}
   r.run('tryPoint('+t.answer+')');assert.equal(r.run('view.state'),'solved');
  }
  assert.equal(r.run('tokens()'),data.problems.filter(p=>p.place==='fair').length);
  for(const p of data.fair.people)for(const out of ['win','loss','stop','win','win','win']){r.run('startGame('+JSON.stringify(p.id)+',0)');r.run('endGame('+JSON.stringify(out)+')')}
  for(const g of data.fair.gifts){r.run('give('+JSON.stringify(g.id)+')');assert(text().join('\n').includes(data.fair.companions[id].gifts[g.id].split('\n')[0]))}
  assert(r.run('tokens()')>=0);r.run("view={step:'fair',fair:true};render()");
  r.run('view=null');r.els.back.onclick();assert.equal(r.run('play.gifts.length'),0);
 }
 for(const [end,id] of [['040','230'],['060','231'],['080','232'],['100','233'],['139','234']]){
  const x=data.scenes[end].historyInserts.find(x=>x.gift);r.run('play=emptyPlay();view=null');r.open(['001',id,end]);assert(!shown(r,x.text));
  r.run("play.gifts.push({id:'book',at:2})");r.open(['001',id,end]);assert(shown(r,x.text),end+' forgets the gift');
 }
 for(const [scene,play] of [['207',"{who:'midori',week:5,out:'win',at:1}"],['172',"...Array(6).fill({who:'rin',week:3,out:'win',at:1})"]]){
  const x=data.scenes[scene].historyInserts.find(x=>x.club);r.run('play=emptyPlay()');r.open(['001',scene]);assert(!shown(r,x.text));r.run('play.games.push('+play+')');r.open(['001',scene]);assert(shown(r,x.text));
 }
 console.log('Passed '+games+' training games, '+FAIR.length+' visits to the fair, '+data.problems.length+' problems and '+FAIR.length*data.fair.gifts.length+' gifts.');
}
/* The shift keeps every distance to the reader, except at the ends of the Human SL range. */
{
 const r=reader(),codes=[...Array(20)].map((_,i)=>20-i+'k').concat([...Array(9)].map((_,i)=>i+1+'d')),step=c=>r.run('rankStep('+JSON.stringify(c)+')'),people=[...data.club.people,...data.fair.people];let clipped=0;
 for(const code of codes){
  r.run('card.rank='+JSON.stringify(code));
  for(const p of people){const e=r.run('engineRank('+JSON.stringify(p.kata)+')'),want=step(p.kata)-step(data.club.hero)+step(code);assert(codes.includes(e));if(want<-19||want>9){clipped++;assert.equal(step(e),want<0?-19:9)}else assert.equal(step(e),want)}
 }
 r.run("card.rank='2k'");for(const p of people)assert.equal(r.run('engineRank('+JSON.stringify(p.kata)+')'),p.kata);
 r.run("card.rank='10k'");assert.equal(r.run("engineRank('3d')"),'6k');
 for(const [h,text] of [[['001','014','143'],'напарник Сота 11 кю, соперники Рин 6 кю и Нана 10 кю'],[['001','015','148'],'напарник Кэй 7 кю, соперники Сота 11 кю и Нана 10 кю'],[['001','014','153'],'напарник Сота 11 кю, соперники Мио 11 кю и Дзюн 10 кю'],[['001','030'],'Кэй 7 кю'],[['001','131'],'Юки 7 кю']]){r.open(h);assert.equal(r.run('storyStrength('+JSON.stringify(h.at(-1))+')'),text)}
 console.log('Passed '+codes.length*people.length+' shifted ranks, '+clipped+' of them at the edge of the range.');
}
/* The form of scene 236: one answer to every field, the name only where it was given, no trust in old saves. */
{
 const r=reader(),text=()=>r.els.story.children.filter(e=>e.tag==='p').map(e=>e.textContent).join('\n'),hit=new Set();let forms=0;
 const all=x=>x.children.flatMap(c=>[c,...(c.children?all(c):[])]);
 for(const name of ['','  ','Саша','$& <b>'])for(const rank of ['','20k','10k','9k','2k','1k','9d'])for(const [style] of data.card.styles){
  r.run('card='+JSON.stringify({name,rank,style,bird:'scarf'}));
  for(const [id,n] of [['237',3],['172',1]]){
   r.open(['001','189','002','003','236','237',...(id==='172'?['172']:[])]);
   const on=data.scenes[id].historyInserts.filter((x,i)=>x.card&&r.run('applies(book.scenes['+JSON.stringify(id)+'].historyInserts['+i+'],new Set(history),cupState(new Set(history)))'));
   assert.equal(on.length,n,id+' '+[name,rank,style]);on.forEach(x=>hit.add(x));assert(!/[{}]|\[\[|\|/.test(text()),text());
   if(id==='172'){const known=!!name.trim();assert.equal(text().includes('Кто-то позвал меня по имени.'),!known);if(known)assert(text().includes('«'+name.trim()+'!»'))}
  }
  forms++;
 }
 for(const id of ['237','172'])for(const x of data.scenes[id].historyInserts.filter(x=>x.card))assert(hit.has(x),'never shown: '+x.text);
 r.run('card=emptyCard()');r.open(['001','189','002','003','236']);const nodes=all(r.els.story);
 const byId=id=>nodes.find(n=>n.id===id);byId('card-name').value='Лев';byId('card-name').oninput();byId('card-rank').value='7k';byId('card-rank').onchange();
 assert.deepEqual(JSON.parse(r.store[KEY]).card,{name:'Лев',rank:'7k',style:'none',bird:''});assert(nodes.some(n=>n.textContent===data.card.reasons['189']));
 r.run("readCard({name:5,rank:'99k',style:'x',bird:'<i>'})");assert.equal(r.run('JSON.stringify(card)'),JSON.stringify({name:'',rank:'',style:'none',bird:''}));
 r.run("readCard({rank:'10k'})");assert.equal(r.run('card.rank'),'10k','the rank from edition 2.8 is kept');
 console.log('Passed '+forms+' filled forms.');
}
const missed=ALL.filter(x=>!hits.has(x));
/* 5. Exact tables from review 7: who drew lots, what Kei says, and both answers to the invitation in 112. */
{
 const r=reader(),base=['001'],text=()=>r.els.story.children.filter(e=>e.tag==='p').map(e=>e.textContent).join('\n');
 const cupPath=(partner,a,b,c)=>['001',partner,'141','143',a,'146','147','148',b,'151','152','153',c,'156','162'];
 const CASES=[
  ['014','145','149','155',88,'1,3,1,1','one'],
  ['014','145','149','154',53,'2,2,2,0','two'],
  ['014','179','182','185',977,'3,1,2,0','none']];
 for(const [partner,a,b,c,seed,points,draw] of CASES){
  r.setSeed(seed);r.open(cupPath(partner,a,b,c));const cup=r.cup(),t=text();
  assert.equal(cup.points.join(),points);assert.equal(r.run('drawFor(cupState(new Set(history)))'),draw);
  assert.equal(/тянул жребий/.test(t),draw!=='none');assert.equal(/Жребий не понадобился/.test(t),draw==='none');
  assert(!/хватало обоим/.test(t));
 }
 const kinds={};
 for(const partner of ['014','015','122'])for(let seed=1;seed<=400;seed++)for(const [a,b,c] of [['179','182','185'],['145','149','155'],['145','149','154'],['180','183','186'],['144','150','154']]){
  r.setSeed(Math.imul(seed,2654435761)>>>0);
  r.open(partner==='122'?['001','122','141','142','146','147','151','152','156','162']:cupPath(partner,a,b,c));
  const t=text(),draw=r.run('drawFor(cupState(new Set(history)))');kinds[draw]=(kinds[draw]||0)+1;
  if(/Мою пару не вытянули|вытянули|бумажке/.test(t))assert.notEqual(draw,'none',partner+' '+seed);
 }
 assert.equal(Object.keys(kinds).length,3);
 for(const [answer,part] of [['203','Программу закрытой группы'],['204','под вычеркнутым бланком']]){
  r.setSeed(977);r.open([...cupPath('014','179','182','185'),'207','164']);assert.equal(r.options().map(o=>o.to).join(),'203,204');
  r.open([...cupPath('014','179','182','185'),'207','164',answer,'167','172','112']);assert(text().includes(part));
 }
 console.log('Passed exact draw tables and both invitation answers.');
}
/* 6. Simulated games between characters: both winners occur, results survive a reload. */
const r=reader();const wins={};
for(const m of ['rin_kei','yuki_rin','aya_mori']){wins[m]={};for(let s=1;s<=4000;s++){r.setSeed(Math.imul(s,2654435761)>>>0);const w=r.run('npcWinner("'+m+'")');wins[m][w]=(wins[m][w]||0)+1;assert.equal(w,r.run('npcWinner("'+m+'")'))}assert.equal(Object.keys(wins[m]).length,2)}
console.log('Passed '+total+' personal-ending × school-outcome × seed routes.');
console.log('Passed '+cupChecks+' cup outcome × partner checks.');
console.log('Passed '+RANDOM+' random walks; Rin left in '+left+'; place in 112: '+JSON.stringify(placed)+'.');
if(missed.length)console.log('Inserts not met in random walks: '+missed.join(', '));
console.log('Simulated winners per 4000 seeds: '+JSON.stringify(wins));
