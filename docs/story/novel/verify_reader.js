/* CPU-only logic smoke test. A real Android/browser UI test remains separate. */
const fs=require('fs'),vm=require('vm'),path=require('path'),assert=require('assert');
const src=fs.readFileSync(path.join(__dirname,'dist','Seventh_Board_Novel.html'),'utf8').match(/<script>([\s\S]*?)<\/script>/)[1];
const data=JSON.parse(fs.readFileSync(path.join(__dirname,'dist','Seventh_Board_Novel.json')));
const KEY='seventh-board-book-v3.0',SCHOOL=['163','164','165'];
class El{
 constructor(tag){this.tag=tag;this.children=[];this.textContent='';this.disabled=false}
 append(...v){this.children.push(...v)}
 replaceChildren(...v){this.children=v}
 setAttribute(){}
}
/* Back takes the decisions of a scene one by one and only then the scene. */
const leave=r=>{const n=r.run('history.length');for(let k=0;k<30&&n>1&&r.run('history.length')===n;k++)r.els.back.onclick()};
function reader(){
 const els={},store={};
 const context={console,Math,JSON,Set,window:{scrollTo(){}},confirm:()=>true,document:{createElement:t=>new El(t),getElementById:id=>els[id]??(els[id]=new El(id))},localStorage:{getItem:k=>store[k],setItem:(k,v)=>{store[k]=v}}};
 vm.createContext(context);vm.runInContext(src,context);
 const run=code=>vm.runInContext(code,context);
 assert.equal(run('view'),null);
 /* Answers every decision of the scenes in the history, another way with every turn of "way". */
 run("globalThis.way=0;globalThis.answer=h=>{const keep=history;play.picks=play.picks.filter(p=>h.includes(p.s));for(let i=0;i<h.length;i++){history=h.slice(0,i+1);(book.scenes[h[i]].beats||[]).forEach((b,n)=>{if(b.kind==='if'||pickOf(h[i],n)||!holds(b.when))return;const on=b.options.map((o,k)=>k).filter(k=>holds(b.options[k].when));if(!on.length)throw Error('no answer in '+h[i]);play.picks.push({s:h[i],n,k:on[way%on.length],at:i+1})})}history=keep}");
 return {els,store,run,open(h){run('play.picks=[];history='+JSON.stringify(h)+';answer(history);render()')},setSeed(n){run('seed='+n)},go(x){run('go('+JSON.stringify(x)+');answer(history);render()')},options:()=>run('currentChoices(book.scenes[history.at(-1)])'),cup:()=>run('cupState(new Set(history))')};
}
const paragraphs=t=>t.split(/\n\s*\n/);
const shown=(r,t)=>paragraphs(r.run('fill('+JSON.stringify(t)+')')).every(p=>r.els.story.children.some(e=>e.textContent===p));
const seatCases=new Set();
/* The name stands right over the line it belongs to, and only marked lines get a name. */
function checkVoices(r,id){
 const kids=r.els.story.children,s=data.scenes[id],ps=paragraphs(r.run('fill('+JSON.stringify(s.text)+')'));let last=null,from=0;
 if(!s.voices||!kids.some(e=>e.textContent===ps.find(p=>p!=='[тут]')))return 0;
 ps.forEach((p,i)=>{const v=s.voices[i];if(p==='[тут]'){last=undefined;return}const at=kids.findIndex((e,j)=>j>=from&&e.textContent===p&&(e.className==='said')===!!v);assert(at>=0,id+': '+p);from=at+1;
  if(v&&v[1]!==last&&last!==undefined&&i){let j=at-1;/* an answer may end with the same speaker: the name then stands over that line */while(j>0&&kids[j].className==='said')j--;assert.equal(kids[j].textContent,v[1],id+': '+p)};last=v?v[1]:null});
 return 1;
}
function checkScene(r,id){
 const seen=r.run('history');
 if(id==='291'&&seen.includes('164')){const h=seen;
   /* January knows who really studies in the closed group. */
   const c=r.cup(),t=r.els.story.children.map(e=>e.textContent).join('\n');
   assert.equal(new Set(c.seats).size,4);assert(!c.seats.includes('Сота')&&!c.seats.includes('Юки'));assert.equal(c.seats.includes('Я'),h.includes('203'));
   for(const n of c.invited)assert(c.seats.includes(n)||['Сота','Юки'].includes(n)||n==='Я'&&!h.includes('203'),n);
   for(const n of c.seats)if(n!=='Я')assert(new RegExp('(сидели|рядом со мной) [^.]*'+n).test(t),n);
   assert.equal(t.includes('Место ей не досталось'),!c.seats.includes('Рин'));assert.equal(t.includes('третий дан, может быть, к лету'),c.seats.includes('Кэй'));
   assert.equal(t.includes('приносила нам шутку'),c.seats.includes('Нана'));assert.equal(t.includes('Моё место ушло'),h.includes('204'));
   assert.equal(t.includes('Сота от своего места отказался'),c.invited.includes('Сота'));seatCases.add(c.invited.filter(n=>!c.seats.includes(n)).sort().join('+')||'-');
  }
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
const FINALES=Object.keys(data.scenes).filter(id=>data.scenes[id].text.includes('[КОНЕЦ')&&data.scenes[id].choices.length).sort();assert.equal(FINALES.length,14);
const WHY=['188','189','190'];
for(const end of FINALES)for(const closure of SCHOOL)for(let seed=1;seed<=3;seed++){
 const r=reader();r.setSeed(seed*977);
 let h=route(end,closure,['001'],'in');assert(h,closure+' '+end);
 for(let i=1;i<h.length;i++){
  if(!r.options().some(o=>o.to===h[i])){h=route(end,closure,h.slice(0,i),'out');assert(h)}
  assert(r.options().some(o=>o.to===h[i]),h.slice(0,i+1).join(' '));
  r.go(h[i]);checkScene(r,h[i]);
  if(h[i]==='162'){assert(r.els.story.children.some(x=>x.className==='scores'));assert.equal(new Set(r.cup().invited).size,4)}
  if(h[i]==='164')for(const x of data.scenes['164'].sportReactions)assert(shown(r,r.cup().invited.includes(x.person)?x.invited:x.notInvited));
 }
 assert.equal(r.els.scene.textContent.split(' ')[1],end);assert.equal(r.options().map(o=>o.to).join(),{'040':'443','123':'447','124':'447','080':'451','100':'455','139':'459'}[end]||'463');
 /* The hero's own answer after every ending: he stays, he goes on his own terms, or he lets the boss decide. */
 for(const [answer,last] of [['288','292'],['289','293'],['290','294']]){
  r.open([...h,'284']);const met=(id,list)=>data.scenes[id].historyInserts.filter(x=>[...(x.requires||[]),...(x.any||[])].some(f=>list.includes(f))&&shown(r,x.text)).length;
  assert.equal(met('284',['286','287']),1);assert.equal(r.options().map(o=>o.to).join(),'288,289,290');
  r.go(answer);assert.equal(met(answer,WHY),1,answer);
  if(answer!=='290'){assert.equal(r.options().map(o=>o.to).join(),'379');r.open([...r.run('history'),'379','291']);checkScene(r,'291');assert(r.els.story.children.some(e=>e.textContent.includes({163:'Договор с семью подписями Дзюн',164:'поставили стеклянную',165:'теперь танцевали'}[closure])),closure)}
  assert.equal(r.options().map(o=>o.to).join(),last);r.go(last);assert.equal(met(last,FINALES),1,end+' '+last);
  assert.equal(r.options().length,0);assert.equal(JSON.parse(r.store[KEY]).history.at(-1),last);
  leave(r);assert.notEqual(r.run('history.at(-1)'),last);
 }
 total++;
}
/* 2. Every cup result with both partners: one partner reaction, the right point, a later echo. */
const ROUNDS=[
 {before:'143',win:['179','144'],loss:['145','180','181'],why:['209','210'],choice:['256','257'],next:'146',echo:'147',opponents:{'014':'Рин Нана','015':'Рин Ая'}},
 {before:'148',win:['182','149'],loss:['150','183','184'],why:['211','212'],choice:['258','259'],next:'151',echo:'152',opponents:{'014':'Кэй Ая','015':'Сота Нана'}},
 ...(data.scenes['187']?[{before:'153',win:['185','154'],loss:['155','186','187'],why:['213','214'],choice:['260','261'],next:'156',echo:null,opponents:{'014':'Мио Дзюн','015':'Мио Дзюн'}}]:[])];
let cupChecks=0;
for(const partner of ['014','015']){
 let prefix=['001',partner,'141'];
 ROUNDS.forEach((round,n)=>{
  const before=[...prefix,...(n?[['147'],['152']][n-1]:[]),round.before];
  const uncounted=round.loss[2];
  for(const steps of [...round.win,...round.loss.slice(0,2)].map(x=>[x]).concat(round.why.map(x=>[uncounted,x]))){
   const out=steps.at(-1),r=reader();r.open(before);const had=r.cup().points[0];
   if(steps.length===2){r.open([...before,uncounted]);checkScene(r,uncounted);assert.equal(r.options().map(o=>o.to).join(),round.why.join())}
   r.open([...before,...steps]);checkScene(r,out);assert.equal(r.options().map(o=>o.to).join(),round.choice.join());
   const reactions=(data.scenes[out].historyInserts||[]).filter(x=>shown(r,x.text));
   assert(reactions.length>=1,out+' has no reaction for '+partner);
   for(const c of round.choice){r.open([...before,...steps,c]);checkScene(r,c);assert.equal(r.options().map(o=>o.to).join(),round.next)}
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
const TALK=['295','216','217','219','220','222','223','225','226','228','229','281','283'];
const RANDOM=Number(process.env.NOVEL_WALKS||3000);const hits=new Map(),ALL=[];
for(const [id,s] of Object.entries(data.scenes))for(const [i,x] of (s.historyInserts||[]).entries())if(!x.club&&!x.gift&&!x.card)ALL.push(id+'#'+i);
let left=0,placed={yes:0,no:0,wait:0,absent:0};
{
 let z=20261227;const rnd=n=>{z=(Math.imul(z,1664525)+1013904223)>>>0;return Math.floor(z/4294967296*n)};
 const r=reader();
 for(let k=0;k<RANDOM;k++){
  r.setSeed(Math.imul(k+1,2654435761)>>>0);const h=['001'];r.run("history=['001'];play.picks=[];way="+k+";answer(history)");
  for(;;){
   const id=h.at(-1),s=data.scenes[id],seen=new Set(h);
   const on=r.run('(()=>{const s=book.scenes['+JSON.stringify(id)+'],seen=new Set(history),cup=cupState(seen);return (s.historyInserts||[]).map(x=>applies(x,seen,cup))})()');
   on.forEach((v,i)=>{if(v)hits.set(id+'#'+i,(hits.get(id+'#'+i)||0)+1)});
   const texts=(s.historyInserts||[]).filter((x,i)=>on[i]);
   /* Since 2.26 a part of the remembered lines stands in the scene itself, after a condition. */
   const ifs=(s.beats||[]).filter(b=>b.kind==='if'&&r.run('holds('+JSON.stringify(b.when)+')'));
   if(id==='162'){
    assert.equal(texts.filter(x=>x.cup.won||x.cup.lost).length,1,'162 result '+h.join(' '));
    assert.equal(texts.filter(x=>(x.cup.in||x.cup.out)&&![...(x.cup.in||[]),...(x.cup.out||[])].includes('Я')).length,1,'162 list '+h.join(' '));
   }
   if(id==='502'){const t=[...texts,...ifs].map(x=>x.text).join(' ');assert.equal(t.includes('Семь минут туда'),seen.has('500'),'502 train '+h.join(' '));assert.equal(t.includes('Пять поездов'),seen.has('501'),'502 bench '+h.join(' '))}
   if(id==='139')assert(seen.has('485')&&seen.has('135'),'139 remembers 485 and 135');
   if(id==='459'||id==='140')assert(seen.has('485'),id+' remembers 485');
   if(id==='162')assert.equal(texts.filter(x=>x.cup.draw).length,1,'162 draw '+h.join(' '));
   if(id==='156')assert.equal(texts.filter(x=>x.cup&&(x.cup.champ||x.cup.share)).length,1,'156 winner '+h.join(' '));
   if(id==='152')assert.equal(texts.filter(x=>x.cup&&x.cup.mine!==undefined).length,seen.has('142')||seen.has('176')?0:1,'152 stake '+h.join(' '));
   if(id==='152'){const pair=['036','052','076','096','135'].some(x=>seen.has(x));assert.equal(TALK.filter(x=>seen.has(x)).length,pair&&!seen.has('282')?1:0,'transfer talk '+h.join(' '))}
   if(id==='203')assert.equal(texts.length,1);
   if(id==='204')assert.equal(texts.length,1);
   if(id==='055')assert.equal(texts.length,1);
   if(id==='112'&&seen.has('164')){
    const place=texts.filter(x=>[...(x.requires||[])].some(y=>['203','204','164'].includes(y)));assert.equal(place.length,1,'112 place '+h.join(' '));
    placed[seen.has('203')?'yes':seen.has('204')?'no':seen.has('153')?'wait':'absent']++;
   }
   if(id==='205'){left++;const end=h.slice(h.findIndex(x=>SCHOOL.includes(x))+1,-1);assert(end.every(x=>x==='203'||x==='204'),'Rin has left, but: '+end.join(' '))}
   const o=r.options();if(!o.length)break;
   const next=o[rnd(o.length)].to;h.push(next);r.run('history.push('+JSON.stringify(next)+');way=(way*31+7)%997;answer(history)');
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
    met.add(who);const p=data.club.people.find(x=>x.id===who),outs=p.kind==='member'?['win+','win','loss','loss+','resign','stop']:['win','loss','stop'];
    for(let n=0;n<2;n++){
     r.run('startGame('+JSON.stringify(who)+','+e.week+')');assert(text().join('').length>5);
     r.run('endGame('+JSON.stringify(outs[(seed+n+i)%outs.length])+')');assert(text().length>=2);games++;
     const talk=r.run('view.talk');if(n)assert.equal(talk,'','second talk on one evening');
     if(talk){assert(p.texts.talk.includes(talk));talked.add(who+p.texts.talk.indexOf(talk))}
    }
    if(seed===1){r.run("view={step:'list',week:"+e.week+'}');const again=JSON.parse(r.run('JSON.stringify(opponentsFor('+e.week+').guests.map(p=>p.id))'));assert(p.kind==='member'||again.includes(who),'visitor left after one game')}
   }
  });
  const kept=r.run('play.games.length');r.run('view=null');leave(r);assert(r.run('play.games.length')<kept,'going back keeps later games');
 }
 for(const p of data.club.people){assert(met.has(p.id),p.id+' never comes');p.texts.talk.forEach((_,i)=>assert(talked.has(p.id+i),p.id+' talk '+(i+1)+' is never told'))}
 for(const [flag,week,who] of [['113',11,'rin'],['103',9,'kei'],['229',11,'yuki']]){r.open(['001',flag,'112']);assert(!JSON.parse(r.run('JSON.stringify(opponentsFor('+week+').members.map(p=>p.id))')).includes(who),who+' after '+flag)}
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
  r.run('view=null');leave(r);assert.equal(r.run('play.gifts.length'),0);
 }
 for(const [end,id] of [['040','230'],['060','231'],['080','232'],['100','233'],['139','234']]){
  const x=data.scenes[end].historyInserts.find(x=>x.gift);r.run('play=emptyPlay();view=null');r.open(['001',id,end]);assert(!shown(r,x.text));
  r.run("play.gifts.push({id:'book',at:2})");r.open(['001',id,end]);assert(shown(r,x.text),end+' forgets the gift');
 }
 for(const [scene,play,key] of [['207',"{who:'midori',week:5,out:'win',at:1}",'midori'],['172',"...Array(6).fill({who:'rin',week:3,out:'win',at:1})",'total'],['172',"...Array(2).fill({who:'fujita',week:7,out:'win',at:1})",'fujita']]){
  const x=data.scenes[scene].historyInserts.find(x=>x.club&&x.club[key]);r.run('play=emptyPlay()');r.open(['001',scene]);assert(!shown(r,x.text));r.run('play.games.push('+play+')');r.open(['001',scene]);assert(shown(r,x.text));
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
/* 6. Editor round 8: legality, resignation, choices with later echoes, the sports arc and rereading. */
{
 const r=reader(),text=()=>r.els.story.children.filter(e=>e.tag==='p').map(e=>e.textContent).join('\n');
 r.open(['001','232']);r.run("openTask('belly',true)");r.run('tryPoint(0)');
 assert.equal(r.run('view.state'),'open');assert.equal(r.run('view.tries'),0);assert.equal(r.run('view.board'),undefined);assert(/дыхания/.test(text()));
 assert.equal(r.run("place('.W.......W'+'.'.repeat(71),0,'B')"),null);
 assert.equal(r.run("place('.WB......WB.......B'+'.'.repeat(62),0,'B')").slice(0,3),'B.B','a capture is legal');
 for(const p of data.problems)for(const q of [p.answer,...Object.keys(p.replies).map(Number)])assert.notEqual(r.run('place('+JSON.stringify(p.board)+','+q+",'B')"),null,p.id+' '+q);
 r.open(['001','014','011']);for(const [out,want] of [['resign','0,1,0'],['stop','0,1,1'],['win','1,1,1']]){r.run("startGame('rin',3)");r.run("endGame("+JSON.stringify(out)+')');assert.equal(r.run("tally('rin')").join(),want)}
 assert.equal(r.cup().points.join(),'0,0,0,0');assert.equal(JSON.parse(r.store[KEY]).play.games.map(g=>g.out).join(),'resign,stop,win');r.run('play=emptyPlay();view=null');
 /* A repeated game: the text must fit how it ended, so a game that was not finished is never counted. */
 for(const [out,key] of [['win','after'],['loss+','after'],['resign','afterResign'],['stop','afterStop']]){const seen=new Set();
  for(let i=0;i<4;i++){r.run("startGame('rin',3)");r.run("endGame("+JSON.stringify(out)+')');if(i){const t=data.club[key].find(x=>shown(r,x));assert(t,'repeat '+out+' '+i);seen.add(t)}}
  assert(seen.size>1);r.run('play=emptyPlay();view=null')}
 /* A visitor and a player of the fair: the button does not say how the game was lost, so the text must not say it either. */
 for(const [who,week] of [['isikawa',13],['courier',5],['candy',0],['student',0]])for(const [out,key,tokens] of [['win','afterAny',8],['loss','afterAny',4],['stop','afterStop',0]]){
  for(let i=0;i<4;i++){r.run("startGame('"+who+"',"+week+")");r.run("endGame('"+out+"')");assert(!/[Пп]одсчитали/.test(text()),who+' '+out);if(i)assert(data.club[key].some(x=>shown(r,x)),who+' '+out+' '+i)}
  if(!week)assert.equal(r.run('tokens()'),tokens,who+' '+out);r.run('play=emptyPlay();view=null')}
 /* Free play: everybody is there, the season table and the story do not change. */
 const table=()=>JSON.stringify(r.els.story.children.filter(e=>e.className==='scores'));
 for(const h of [['001','191','112'],['001','191','205','284','290','294'],['001','191','288','292'],['001','191','289','293']]){
  r.open(h);const before=table(),story=text();r.run("view={step:'list',week:13};render()");const names=JSON.stringify(r.els.choices.children);
  for(const p of data.club.people)assert(names.includes(p.labels[0]),h.at(-1)+': '+p.id);
  for(const p of data.club.people)for(const out of ['win','loss','stop'])for(let i=0;i<4;i++){r.run("startGame('"+p.id+"',13)");r.run("endGame('"+out+"')")}
  assert(text().includes('Счёт в свободной игре: 4:4, прервано: 4.'));r.run("view={step:'list',week:13};render()");assert(text().includes('Счёт свободной игры: побед '+4*data.club.people.length));
  r.run('view=null;render()');assert.equal(table(),before,h.at(-1)+': season table');assert.equal(text(),story,h.at(-1)+': story');r.run('play=emptyPlay();view=null')}
 {r.run("play.games.push(...Array(8).fill({who:'fujita',week:13,out:'win',at:1}))");r.open(['001','172']);assert(!text().includes('господин Фудзита. Доска'));r.run('play=emptyPlay();view=null')}
 const has=(h,...parts)=>{r.open(h);const t=text();for(const p of parts)assert(p[0]==='!'?!t.includes(p.slice(1)):t.includes(p),h.at(-1)+': '+p+'\n'+t)};
 const opts=h=>{r.open(h);return r.options().map(o=>o.to).join()};
 /* Mio: the reader rubs the caption out, or she does it herself. */
 assert.equal(opts(['001','071','072','238','239','076','078']),'248,249');assert.equal(opts(['001','078','248']),'241,282');assert.equal(opts(['001','078','249']),'250');
 has(['001','072','078','249','250','080'],'ластиком в клюве','!под зонтиком');has(['001','072','078','248','241','080'],'под зонтиком','!ластиком в клюве');
 /* Nana: a promise from 243 or 244 can be kept or not. */
 assert.equal(opts(['001','048','052','243','218']),'251,252');assert.equal(opts(['001','047','052','244','218']),'251,252');
 has(['001','047','052','244','218','251'],'Это про меня','я тебе не поверила');has(['001','048','052','243','218','251'],'Я поднял карточку','дотерпел до конца');
 has(['001','047','052','244','218','251','220','231','206'],'я не умерла');has(['001','047','052','244','218','252','220','231','206'],'из вежливости','!не сразу поверила');
 for(const end of ['123','124'])for(const c of ['251','252'])assert.equal(data.scenes[end].historyInserts.filter(x=>(r.open(['001','052','218',c,end]),shown(r,x.text))).length,1);
 /* Aya: both requests, both answers, in the last round or not. */
 for(const ask of ['225','226'])for(const ans of ['246','247'])for(const seat of [[],['177'],['142']]){
  const h=['001','014','096','098','224',ask,'233','245',ans,'152',...seat];
  has(h.slice(0,8),ask==='225'?'с начальником поговоришь сам':'просто побыть рядом','Там внизу была его почта');
  has(['001','014',...(seat[0]==='142'?seat:[]),'096','245',ans,'152'],...(seat[0]==='142'?['!ошибка в дате']:[ans==='246'?'Про бланк можно':'Исправлять я не буду']));
  has([...h,'156','172','253'],ans==='246'?'три кабинета':'что об этом думает Ая');assert.equal(r.options().map(o=>o.to).join(),'254,255,280');
  has([...h,'253','254','100'],'Можно подсказать?');has([...h,'253','255','100'],'Я всё ещё немного сержусь');
 }
 /* The game that Kei promised. */
 assert.equal(opts(['001','103','107','109']),'262,408');assert.equal(opts(['001','104','107','109']),'408');
 has(['001','103','262','263','111','112'],'против его хода');has(['001','103','262','264','111','112'],'странный ход');has(['001','103','111','112'],'обещанную после второго тура');
 r.open(['001','103','262']);assert.equal(r.run("storyStrength('262')"),'Кэй 2 дан');
 /* The same school, three cups: the hero's own arc differs. */
 const cup=(partner,w,c1,c2,c3)=>['001','189',partner,'141','143',w?'144':'145',c1,'146','147','148',w?'149':'150',c2,'151','152','153',w?'154':'155',c3,'156'],arcs=new Set();
 for(const partner of ['014','015'])for(const w of [true,false])for(const [a,b,c] of [['256','258','260'],['257','259','261']]){
  const h=cup(partner,w,a,b,c),i=h.indexOf('156');let arc='';
  for(const n of [h.indexOf('148'),h.indexOf('153'),i]){r.open(h.slice(0,n+1));arc+=text()}
  has(h,w?'Во всех трёх стояла победа':'Ни одной победы');r.open([...h,'162','207','163','172']);arc+=text();arcs.add(arc);
  assert.equal(data.scenes['172'].historyInserts.filter(x=>(x.requires||[]).includes(a)&&shown(r,x.text)).length,1);
 }
 assert.equal(arcs.size,8);has(['001','189','122','141','142','146','147','151','152','156'],'болею за белых');has(['001','189','014','141','143','145','256','146','147','176','151','152','156'],'Я там только посидела');
 for(const who of ['036','052','076','096','135'])assert.equal(new Set([cup('014',true,'256','258','260'),cup('014',false,'256','258','260'),['001','122','141','142','146','147','151','152','156']].map(h=>{r.open([...h.slice(0,-1),who,'156']);const on=data.scenes['156'].historyInserts.filter(x=>(x.requires||[]).includes(who)&&shown(r,x.text));assert.equal(on.length,1);return on[0].text})).size,3);
 /* Scene 153: nobody discusses the plan after Mori's rule, and the clock starts last. */
 for(const partner of ['014','015'])for(const plan of ['258','259']){r.open(['001',partner,'143','152',plan,'153']);const t=text();assert(t.trim().endsWith('И пустил часы.'),partner+' '+plan+t.slice(-200))}
 has(['001','057','283','121'],'всё ещё должен позицию','!как договаривались');has(['001','058','283','121'],'Не раздумал','!должен позицию');
 /* Why Dzun votes the way he does, and the hero's first answer in every kind of ending. */
 has(['001','173','152'],'Третья сошлась');has(['001','174','152'],'опять сломал');has(['001','173','207'],'Без стола'.toLowerCase(),'пять против');
 for(const seed of [1,2,3,4,5,6,7,8]){r.setSeed(seed*977);r.open([...cup('014',true,'256','258','260'),'174','162','207']);const t=text();assert(t.includes(r.cup().invited.includes('Дзюн')?'сам и спрошу':'отдам листок тому'));assert(t.includes('четыре против'))}
 for(const end of ['112','118','119','120','121','140','172','205'])for(const why of ['188','189','190'])assert(data.scenes[end].historyInserts.filter(x=>(x.requires||[]).includes(why)).some(x=>(r.open(['001',why,'036',end]),shown(r,x.text))),end+' '+why);
 for(const end of ['163','164','165'])assert(opts(['001','142','156',end]).split(',').includes('172'));
 /* Edition 2.14: Kei on Tuesday, and what he does with it before the vote. */
 for(const from of [['276'],['110','278'],['059','279'],['110','276','111'],['059','278','206']])assert.equal(opts(['001','014','143','154','260','156',...from]),{'110':'111','059':'206'}[from[0]]&&from.length===2?{'110':'111','059':'206'}[from[0]]:'307');
 /* Round 9. The editor's own route: the hero and Sota give both places away. */
 {const h='001 190 002 003 236 237 005 006 007 009 010 012 013 014 016 017 018 019 285 287 020 101 102 103 141 143 144 257 146 105 106 107 161 174 147 148 149 258 151 109 262 263 110 157 160 175 268 269 152 153 154 260 156 272 277 278 111 265 266 162 207 164 204'.split(' ');
  const r=reader();r.setSeed(1);for(const skip of [[],['167']]){r.open([...h,...skip,'172','112','284','288','291']);const c=r.cup();
   assert.deepEqual([...c.points],[3,1,2,0]);assert.deepEqual([...c.invited].sort(),['Ая','Кэй','Сота','Я'].sort());assert.deepEqual([...c.seats],['Кэй','Ая','Рин','Нана']);
   const t=r.els.story.children.map(e=>e.textContent).join('\n');assert(t.includes('сидели Кэй, Ая, Рин и Нана.'));assert(!t.includes('Место ей не досталось'));assert(t.includes('Кто ждёт?')===false)}
  r.open([...h.slice(0,-1),'203','172','112','284','288','291']);assert.deepEqual([...r.cup().seats],['Я','Кэй','Ая','Рин']);
  r.open([...h.slice(0,-2),'163','172','112','284','288','291']);assert(r.els.story.children.some(e=>e.textContent.includes('Кто ждёт?')));
  for(const end of ['292','293','294']){r.open([...h,'172','112','284',{292:'288',293:'289',294:'290'}[end],end]);assert(r.els.choices.children.some(e=>JSON.stringify(e).includes('Свободная игра, вне истории')),end);assert(r.els.choices.children.some(e=>JSON.stringify(e).includes('не входит в историю')),end+' free play note')}
 }
 has(['001','163','288','291'],'Следующий','!Кто ждёт?');has(['001','052','252','283','206'],'Сегодня без сторожа','!дала мне карточку');has(['001','052','252','219','206'],'засмеялся из вежливости','!Сегодня без сторожа');
 has(['001','080','288','292'],'сама обвела свою птицу','!Теперь не сотрёшь');has(['001','036','216','040','289','293'],'правую');has(['001','036','217','040','289','293'],'До января','!правую');
 assert.equal(opts(['001','096','268','270','224']),'225,226,295');assert.equal(opts(['001','295']),'364');has(['001','096','270','295','245'],'не сегодня','!На ярмарке');has(['001','096','270','225','233','245'],'На ярмарке я это письмо','!не сегодня');
 for(const [x,part] of [[['269'],'неделю ждал'],[['270'],'Оно было его'],[['271','275','277','278'],'Я начал в субботу'],[['271','275','277','279'],'Мори при всех извинялся, а ты'],[['271','275','277','279'],'!Я начал в субботу'],[['271','275','277','278'],'!Мори при всех извинялся, а ты'],[['271','276'],'Я не стал его поправлять']])has(['001',...x,'172'],part);
 for(const [x,part] of [['163','рамка с нашими семью подписями'],['164','стеклянная дверь'],['165','через стену танцуют']])has(['001',x,'290','294'],part);
 /* Aya's letter: three ways to deal with it, and Mori's apology can still be stopped. */
 assert.equal(opts(['001','175','268']),'269,270,271');assert.equal(['269','270','271'].map(x=>opts(['001',x,'156'])).join(),'272,273,274');assert.equal(opts(['001','271','274']),'275,276');
 for(const x of ['272','273','275'])assert.equal(opts(['001',x]),'277');assert.equal(opts(['001','277']),'278,279');
 has(['001','275','277','278'],'На тебя я тоже сержусь');has(['001','272','277','278'],'!На тебя я тоже сержусь');has(['001','159','277','278'],'Подпись я не заберу');
 has(['001','277','207'],'ходили к хозяину здания','!Простите ещё раз за потерянное');has(['001','276','207'],'Простите ещё раз за потерянное','!ходили к хозяину здания');
 has(['001','277','172'],'прозрачную плёнку');has(['001','276','172'],'Под обложкой? Надо же');has(['001','276','288','291'],'потерял важное письмо');has(['001','277','163','288','291'],'Сота занял Ае место');
 for(const [x,part] of [['269','Четыре дня продержалась'],['270','пойти не к кому'],['271','решила, что так можно']])has(['001','096',x,'225','245'],part);
 /* The hero is free not to forgive, and the couple is not mentioned after a break. */
 assert.equal(opts(['001','052','243','252']),'219,220,283');assert.equal(opts(['001','135','227']),'228,229,281');
 assert.equal(opts(['001','078','059','052','283','172']),'121,119'.split(',').slice(0,1).concat('080').join());assert.equal(opts(['001','076','078','282','172']),'119');assert.equal(opts(['001','135','137','281','172']),'140');
 assert.equal(opts(['001','076','282','269']),'235,364');{const r=reader();let n=0;for(const id of Object.keys(data.scenes)){r.open([id]);n+=checkVoices(r,id)}assert.equal(n,Object.values(data.scenes).filter(s=>s.voices).length);console.log('Passed the speakers of '+n+' scenes.')}
 has(['001','253','271','280'],'И ещё конверт');has(['001','253','269','280'],'!И ещё конверт');
 for(const [h,part] of [[['015','143'],'на каком ходу он начинает нервничать'],[['014','143'],'счёт всех его партий'],[['122','142'],'десятки его партий'],[['015','143','176'],'десятки его партий']]){
  r.open(['001',...h,'156','265']);assert.equal(text().includes('на каком ходу он начинает нервничать'),part==='на каком ходу он начинает нервничать',h.join(' '));assert.equal(r.options().map(o=>o.to).join(),'266,267');
 }
 has(['001','156','265','266','162','207'],'Я с марта без работы');has(['001','156','265','267','162','207'],'Все успели после работы','!без работы');
 for(const end of ['163','164','165']){has(['001','156','265','266','162','207',end],'Ты с весны приходил ко мне в нём');has(['001','156','265','267','162','207',end],'заходи к часу')}
 console.log('Passed the routes of review 8 and editions 2.14 and 2.15.');
 /* Edition 2.20: the case of the lost paper, the slips under the felt, the night in the snow. */
 assert.equal(opts(['001','018','296']),'297,298,019');assert.equal(opts(['001','296','297']),'019');assert.equal(opts(['001','296','298']),'019');
 assert.equal(opts(['001','299']),'300,301');for(const x of ['300','301'])assert.equal(opts(['001','299',x]),'141');
 has(['001','298','268'],'прижимала обёртку ладонью');has(['001','268'],'!прижимала обёртку');
 has(['001','297','156','265'],'на пятой неделе, в шутку');has(['001','276','156','265'],'Четырнадцатого сентября тоже был вторник','Значит, нас трое');has(['001','277','156','265'],'на Аю одну','!Значит, нас трое');
 has(['001','277','156','265','266','162','207'],'я видел, как ты взяла письмо');for(const h of [['276','265','266'],['277','265','267']])has(['001','156',...h,'162','207'],'!я видел, как ты взяла письмо');
 const CLUE={'036':'ревновать Рин умеет','052':'Два раза и с рисунком','076':'Я бы не удержалась','096':'Я бы поставила дату','131':'Ты меня с кем-то путаешь'};
 for(const [who,part] of Object.entries(CLUE)){has(['001','300',who,'151'],'Будем знакомы',part);has(['001','301',who,'151'],'!Будем знакомы','!'+part)}
 has(['001','300','175'],'Он в понедельник простудился');has(['001','301','175'],'!простудился');
 /* Every pair has its own night; without a pair, and after a break, the hero spends it with Sota. */
 for(const [who,cut,night,from] of [['036',null,'302',['276']],['076','282','304',['277','278']],['096',null,'305',['276']],['135','281','306',['277','279']],['052','283','303',['059','276','206']]]){
  assert.equal(opts(['001',who,'156',...from]),night);if(cut)assert.equal(opts(['001',who,cut,'156',...from]),'307');
  assert.equal(opts(['001',who,'156',...from,night]),'377');
 }
 for(const [h,part] of [[['275'],'Про это потом'],[['277'],'опять начал её понимать'],[['276'],'Мори жалко'],[['300'],'Болел. Я тебе чуть не проговорился'],[['301'],'Я сказал, что ты думаешь']])has(['001',...h,'156','307'],part);
 has(['001','246','277','305'],'Про снег говорить можно','ждала, что кто-нибудь рассердится');has(['001','247','276','305'],'Снег я не устраивала','открываю рот');
 /* Whoever left the slips is revealed once, and the last slip comes in January. */
 for(const x of ['300','301']){
  has(['001',x,'166'],'од седьмым столом','!Хитрый');has(['001',x,'307','166'],'Хитрый','!од седьмым столом');has(['001',x,'307','167'],'Хитрый');has(['001',x,'167'],'восемьдесят девять');
  for(const k of ['166','167','307']){has(['001',x,k,'288','291'],'Кажется, мы уже играли');has(['001',x,k,'290','294'],'Кажется, мы уже играли')}
  has(['001',x,'288','291'],'господин Такэда, с работы');
 }
 console.log('Passed the three moves of edition 2.20.');
}
/* The games of the story: the table on the last page counts them, and the hidden strength stays hidden. */
{
 const r=reader(),flat=()=>[...r.els.story.children,...r.els.choices.children].map(e=>JSON.stringify(e)).join('\n');let seenGames=0;
 for(const [id,g] of Object.entries(data.games)){
  r.open(['001','014',id]);const t=flat();assert(t.includes('Сыграйте эту партию на доске'),id);
  if(!g.pairs)assert(t.includes(g.opponent+' '+g.rank+(g.size===9?', доска 9×9':'')),id+' strength');
  if(g.hiddenRank)assert(!t.includes(g.hiddenRank),id+' shows the hidden strength');
  for(const x of [...g.win,...g.loss]){assert(data.scenes[x].choices.length,x);seenGames++}
 }
 console.log('Passed '+Object.keys(data.games).length+' story games with '+seenGames+' outcomes.');
}
/* Rereading: nothing is skipped on the first reading, later only unchanged text, and never a decision. */
{
 const r=reader(),walk=(want,n=400)=>{const seen=[];while(n--){const o=r.options();if(!o.length)break;seen.push(r.run('history.at(-1)'));r.go((o.find(x=>want.includes(x.to))||o[0]).to)}return seen};
 const RIN=['189','003','014','021','036'],YUKI=['189','003','014','125','135'];let skipped=0,brief=0;
 const fast=(want)=>{let n=500;const read=[];while(n--){
   if(r.run('canSkip()')){
    const from=r.run('history.length');const h=r.run('history').slice();r.run('skipRead()');const to=r.run('history').slice();assert(to.length>from);
    for(let i=from-1;i<to.length-1;i++){const id=to[i];assert(![...Object.keys(data.games),'146','151','156','162','236'].includes(id));r.run('history='+JSON.stringify(to.slice(0,i+1)));assert.equal(r.options().length,1);assert(r.run('blocksOf(here()).every(isOld)'),'unread text was skipped in '+id);skipped++}
    r.run('history='+JSON.stringify(to));
    if(!(data.scenes[to.at(-1)].beats||[]).length)assert(r.els.choices.children.some(e=>String(e.textContent).startsWith('Промотано')));
   }
   const id=r.run('history.at(-1)');read.push(id);if(r.run('!!shortOf(book.scenes[here()])'))brief++;
   const o=r.options();if(!o.length)break;r.go((o.find(x=>want.includes(x.to))||o[0]).to)}return read};
 for(const [first,second] of [[RIN,YUKI],[YUKI,RIN]]){
  r.run('memory={old:new Set(),now:new Set()}');r.setSeed(977);r.run("history=['001'];render()");
  const h=r.run('history');assert(!r.run('canSkip()'));walk(first);assert.equal(r.run('memory.old.size'),0);const run1=r.run('history').slice();
  r.els.reset.onclick();assert.equal(r.run('history').length,1);assert(r.run('memory.old.size')>50);assert.equal(r.run('memory.now.size'),0);
  assert(!r.run('!!shortOf(book.scenes["001"])'),'a scene with decisions is never shortened');
  skipped=brief=0;r.setSeed(5);const read=fast(second);
  console.log('Second playthrough: '+r.run('history').length+' scenes, '+skipped+' skipped, '+brief+' in the short version.');
  r.els.back.onclick();assert.equal(r.run('skipped.length'),0);
 }
 /* Almost every scene holds a decision now, so a skip is short. A known scene without one can still be skipped, a scene with one never. */
 {const plain=Object.keys(data.scenes).filter(id=>!(data.scenes[id].beats||[]).some(b=>b.options)&&!data.scenes[id].eyes&&data.scenes[id].choices.length===1&&!data.games[id]);let can=0;
  for(const id of plain){r.run('view=null;memory={old:new Set(),now:new Set()}');r.open(['001',id]);assert(!r.run('canSkip()'),id+' is new');r.run('blocksOf(here()).forEach(t=>memory.old.add(mark(t)))');if(r.run('canSkip()'))can++}
  assert(can>plain.length/2,'skipped '+can+' of '+plain.length);
  for(const id of ['511','265','291']){r.open(['001',id]);r.run('blocksOf(here()).forEach(t=>memory.old.add(mark(t)))');assert(!r.run('canSkip()'),id+' has a decision')}
  console.log('Passed the skip of '+can+' known scenes without a decision.')}
 /* Every other pair of eyes is met once, in the written order, and only after that person's ending. */
 for(const [id,x] of Object.entries(data.scenes))if(x.eyes){
  r.run('memory={old:new Set(),now:new Set()};full=false;view=null;memory.old.add(mark(book.scenes['+JSON.stringify(id)+'].text))');r.open(['001',id]);
  assert.equal(r.run('shortOf(book.scenes[here()]).who'),undefined);
  for(const e of x.eyes)r.run('memory.old.add(mark(book.scenes['+JSON.stringify(e.after[0])+'].text))');
  for(const e of x.eyes){r.run('render()');assert.equal(r.run('shortOf(book.scenes[here()]).who'),e.who);assert(shown(r,e.text));assert(r.els.story.children.some(n=>n.textContent==='Глазами '+e.who));assert(!r.run('canSkip()'));r.run('memory.old.add(mark(shortOf(book.scenes[here()]).text))')}
  assert.equal(r.run('shortOf(book.scenes[here()]).who'),undefined);r.run('full=true;render()');assert(shown(r,x.text));r.run('full=false');
 }
 /* A new edition of a text is unread again; the memory survives a reload but does not touch the route. */
 const saved=JSON.parse(r.store['seventh-board-read-v1']);assert(saved.old.length>50);
 const short=Object.keys(data.scenes).find(id=>data.scenes[id].again);
 if(short){const s='book.scenes["'+short+'"]';r.run('memory.old.add(mark('+s+'.text))');r.open(['001',short]);assert(r.run('!!shortOf('+s+')'));r.run(s+'.text+=" "');assert(!r.run('!!shortOf('+s+')'));assert(!r.run('canSkip()'));}
}
/* Decisions: every answer of every scene can be chosen, its text and note are shown, and going back takes it away. */
{
 const r=reader();let answers=0,scenes=0;const all=()=>r.els.story.children.map(e=>e.textContent);
 for(const [id,s] of Object.entries(data.scenes)){
  const own=(s.beats||[]).some(b=>b.options);if(!own)continue;scenes++;
  const met=new Set(),want=s.beats.reduce((n,b)=>n+(b.options||[]).length,0),before=[['001',id],['001','003',id],['001','004',id]];
  s.beats.forEach((b,n)=>(b.options||[]).forEach((o,k)=>{
   /* The conditions are checked by the random walks; here each answer is opened by force. */
   r.run('play=emptyPlay();history='+JSON.stringify(id==='001'?['001']:['001',id]));
   r.run('for(let m=0;m<'+n+';m++){const b=book.scenes['+JSON.stringify(id)+'].beats[m];if(b.options)play.picks.push({s:'+JSON.stringify(id)+',n:m,k:0,at:history.length})}');
   r.run('pick('+[JSON.stringify(id),n,k].join()+')');const t=all();assert(t.some(x=>x&&x.endsWith(o.label)),id+' '+o.label);
   if(o.note)assert(t.includes(o.note));if(o.text)assert(paragraphs(r.run('fill('+JSON.stringify(o.text)+')')).every(p=>t.includes(p)),id+' '+o.label);
   const had=r.run('play.picks.length');r.els.back.onclick();assert.equal(r.run('play.picks.length'),had-1);answers++;
  }));
 }
 console.log('Passed '+answers+' answers in '+scenes+' scenes with decisions.');
}
/* 7. Simulated games between characters: both winners occur, results survive a reload. */
const r=reader();const wins={};
for(const m of ['rin_kei','yuki_rin','aya_mori']){wins[m]={};for(let s=1;s<=4000;s++){r.setSeed(Math.imul(s,2654435761)>>>0);const w=r.run('npcWinner("'+m+'")');wins[m][w]=(wins[m][w]||0)+1;assert.equal(w,r.run('npcWinner("'+m+'")'))}assert.equal(Object.keys(wins[m]).length,2)}
console.log('Passed '+total+' personal-ending × school-outcome × seed routes.');
console.log('Passed '+cupChecks+' cup outcome × partner checks.');
{const r=reader();for(let seed=1;seed<=300;seed++){r.setSeed(seed);for(const [who,...games] of [['014','143','154'],['015','143','154'],['014','181','209','155'],['122','142']])for(const later of [['167'],[]]){
 const h=['001',who,...(who==='122'?['142']:['141',...games.slice(0,-1),'147','149',games.at(-1)]),'156','162','207','164'];r.open(h);const mine=r.cup().invited.includes('Я');
 for(const x of mine?['203','204']:[null]){r.open([...h,...(x?[x]:[]),...later,'172','112','284','288','291']);if(r.cup().max===3)checkScene(r,'291')}}}
 for(const x of ['-','Сота','Я','Сота+Я'])assert(seatCases.has(x),x+' of '+[...seatCases])}
console.log('Passed the closed group; places given away by: '+[...seatCases].join(' | ')+'.');
console.log('Passed '+RANDOM+' random walks; Rin left in '+left+'; place in 112: '+JSON.stringify(placed)+'.');
if(missed.length)console.log('Inserts not met in random walks: '+missed.join(', '));
console.log('Simulated winners per 4000 seeds: '+JSON.stringify(wins));
