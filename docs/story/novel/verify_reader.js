/* CPU-only logic smoke test. A real Android/browser UI test remains separate. */
const fs=require('fs'),vm=require('vm'),path=require('path'),assert=require('assert');
const src=fs.readFileSync(path.join(__dirname,'dist','Seventh_Board_Novel.html'),'utf8').match(/<script>([\s\S]*?)<\/script>/)[1];
const data=JSON.parse(fs.readFileSync(path.join(__dirname,'dist','Seventh_Board_Novel.json')));
const KEY='seventh-board-book-v2.4',SCHOOL=['163','164','165'];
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
function route(end,closure,h,banned){
 const id=h.at(-1);
 if(id===end)return h.includes(closure)?h:null;
 for(const c of data.scenes[id].choices){
  if(!c.requires.every(x=>h.includes(x))||c.forbids.some(x=>h.includes(x))||(c.place&&c.place===banned))continue;
  const x=c.ifVisited&&!h.includes(c.ifVisited)?c.otherwise:c.to;
  if(SCHOOL.includes(x)&&x!==closure)continue;
  const z=route(end,closure,[...h,x],banned);if(z)return z;
 }
 return null;
}
for(const end of data.stats.terminalScenes)for(const closure of SCHOOL)for(let seed=1;seed<=3;seed++){
 const r=reader();r.setSeed(seed*977);
 let h=route(end,closure,['001'],'in');assert(h,closure+' '+end);
 for(let i=1;i<h.length;i++){
  if(!r.options().some(o=>o.to===h[i])){h=route(end,closure,h.slice(0,i),'out');assert(h)}
  assert(r.options().some(o=>o.to===h[i]),h.slice(0,i+1).join(' '));
  r.go(h[i]);checkScene(r,h[i]);
  if(h[i]==='162'||h[i]==='164'){assert(r.els.story.children.some(x=>x.className==='scores'));assert.equal(new Set(r.cup().invited).size,4)}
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
const RANDOM=Number(process.env.NOVEL_WALKS||3000);const hits=new Map(),ALL=[];
for(const [id,s] of Object.entries(data.scenes))for(const [i,x] of (s.historyInserts||[]).entries())ALL.push(id+'#'+i);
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
const missed=ALL.filter(x=>!hits.has(x));
/* 4. Simulated games between characters: both winners occur, results survive a reload. */
const r=reader();const wins={};
for(const m of ['rin_kei','yuki_rin','aya_mori']){wins[m]={};for(let s=1;s<=4000;s++){r.setSeed(Math.imul(s,2654435761)>>>0);const w=r.run('npcWinner("'+m+'")');wins[m][w]=(wins[m][w]||0)+1;assert.equal(w,r.run('npcWinner("'+m+'")'))}assert.equal(Object.keys(wins[m]).length,2)}
console.log('Passed '+total+' personal-ending × school-outcome × seed routes.');
console.log('Passed '+cupChecks+' cup outcome × partner checks.');
console.log('Passed '+RANDOM+' random walks; Rin left in '+left+'; place in 112: '+JSON.stringify(placed)+'.');
if(missed.length)console.log('Inserts not met in random walks: '+missed.join(', '));
console.log('Simulated winners per 4000 seeds: '+JSON.stringify(wins));
