/* CPU-only logic smoke test. A real Android/browser UI test remains separate. */
const fs=require('fs'),vm=require('vm'),path=require('path'),assert=require('assert');
const file=path.join(__dirname,'dist','Seventh_Board_Novel.html');
const src=fs.readFileSync(file,'utf8').match(/<script>([\s\S]*?)<\/script>/)[1];
const data=JSON.parse(fs.readFileSync(path.join(__dirname,'dist','Seventh_Board_Novel.json')));
class El{
 constructor(tag){this.tag=tag;this.children=[];this.textContent='';this.disabled=false}
 append(...vals){this.children.push(...vals)}
 replaceChildren(...vals){this.children=vals}
 setAttribute(){}
}
let total=0;
for(const end of data.stats.terminalScenes){
 for(const closure of ['163','164','165']){
  const dfs=(id,h)=>{
   if(id===end)return h.includes(closure)?h:null;
   for(const c of data.scenes[id].choices){
    if(!c.requires.every(x=>h.includes(x))||c.forbids.some(x=>h.includes(x)))continue;
    const x=c.ifVisited&&!h.includes(c.ifVisited)?c.otherwise:c.to;
    if((['163','164','165'].includes(x)&&x!==closure))continue;
    const z=dfs(x,[...h,x]);if(z)return z;
   }return null;
  };
  const h=dfs('001',['001']);assert(h,closure+' '+end);
  const els={};const store={};
  const context={console,Math,JSON,Set,window:{scrollTo(){}},confirm:()=>true,document:{createElement:t=>new El(t),getElementById:id=>els[id]??(els[id]=new El(id))},localStorage:{getItem:k=>store[k],setItem:(k,v)=>{store[k]=v}}};
  vm.createContext(context);vm.runInContext(src,context);
  for(let i=1;i<h.length;i++){
   const options=vm.runInContext('currentChoices(book.scenes[history.at(-1)])',context);
   assert(options.some(o=>o.to===h[i]),h.slice(0,i).join(' '));
   vm.runInContext('go('+JSON.stringify(h[i])+')',context);
   if(h[i]==='164'){
     assert(els.story.children.some(x=>x.className==='scores'));
     const cup=vm.runInContext('cupState(new Set(history))',context);
     assert.equal(new Set(cup.invited).size,4);
     for(const x of data.scenes['164'].sportReactions)assert(els.story.children.some(e=>e.textContent===(cup.invited.includes(x.person)?x.invited:x.notInvited)));
   }
   for(const item of data.scenes[h[i]].historyInserts||[]){
     const seen=new Set(h.slice(0,i+1));
     const applies=(item.requires||[]).every(x=>seen.has(x))&&!(item.forbids||[]).some(x=>seen.has(x));
     assert.equal(item.text.split(/\n\s*\n/).every(t=>els.story.children.some(e=>e.textContent===t)),applies,h[i]+' context mismatch');
   }
  }
  assert.equal(els.scene.textContent.split(' ')[1],end);
  assert.equal(vm.runInContext('currentChoices(book.scenes[history.at(-1)]).length',context),0);
  assert.equal(JSON.parse(store['seventh-board-book-v2.1']).history.at(-1),end);
  els.back.onclick();assert.notEqual(vm.runInContext('history.at(-1)',context),end);
  total++;
 }
}
let cupChecks=0;
for(const partner of ['014','015'])for(const [out,won] of [['179',1],['144',1],['145',0],['180',0],['181',0]]){
 const store={},els={};
 const context={console,Math,JSON,Set,window:{scrollTo(){}},confirm:()=>true,document:{createElement:t=>new El(t),getElementById:id=>els[id]??(els[id]=new El(id))},localStorage:{getItem:k=>store[k],setItem:(k,v)=>{store[k]=v}}};
 vm.createContext(context);vm.runInContext(src,context);
 vm.runInContext('history='+JSON.stringify(['001',partner,'141','143',out,'146'])+';render()',context);
 const cup=vm.runInContext('cupState(new Set(history))',context);
 assert.equal(cup.points[0],won,partner+' '+out);
 for(const scene of [out,'147']){
  vm.runInContext('history='+JSON.stringify(['001',partner,'141','143',...(scene===out?[out]:[out,'146','147'])])+';render()',context);
  const shown=(data.scenes[scene].historyInserts||[]).filter(x=>x.requires.every(y=>[partner,out].includes(y)));
  assert.equal(shown.length,1,scene+' needs one reaction for '+partner+' '+out);
  assert(shown[0].text.split('\n\n').every(t=>els.story.children.some(e=>e.textContent===t)));
 }
 cupChecks++;
}
console.log('Passed '+cupChecks+' first-round outcome × partner checks.');
console.log('Passed '+total+' personal-ending × school-outcome routes (JavaScript logic and storage).');
