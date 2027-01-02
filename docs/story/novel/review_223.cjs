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
const r=reader();console.log(r.run(`(()=>{
let z=20261227;const rnd=n=>{z=(Math.imul(z,1664525)+1013904223)>>>0;return Math.floor(z/4294967296*n)};
let words=[],sizes=[],routes={},seen=new Set(),order={};
for(let k=0;k<3000;k++){
 seed=Math.imul(k+1,2654435761)>>>0;history=['001'];let n=0;
 for(;;){let id=here();seen.add(id);n+=blocksOf(id).join(' ').replaceAll('[тут]','').match(/[а-яёa-z0-9]+(?:-[а-яёa-z0-9]+)*/gi)?.length||0;let o=currentChoices(book.scenes[id]);if(!o.length)break; history.push(o[rnd(o.length)].to);}
 words.push(n);sizes.push(history.length);let x=history.filter(i=>['500','501','504','505','508','509'].includes(i)).join('/');routes[x]=(routes[x]||0)+1;let t=history.filter(i=>['485','490','135','139','459','415','494'].includes(i)).join('/');order[t]=(order[t]||0)+1
}
let summary=a=>{a.sort((a,b)=>a-b);return [a[0],a[1499],a[1500],a.at(-1)]};return [summary(words),summary(sizes),routes,order,seen.size]
})()`));
console.log(r.run(`(()=>{
let z=20261227;const rnd=n=>{z=(Math.imul(z,1664525)+1013904223)>>>0;return Math.floor(z/4294967296*n)};
for(let k=0;k<3000;k++){
seed=Math.imul(k+1,2654435761)>>>0;history=['001'];
for(;;){let id=here();if(id==='168'&&[2,7].every(i=>blocksOf(id).includes(book.scenes[id].historyInserts[i].text)))return [k,seed,history.length,history.filter(x=>['036','195','164','168'].includes(x))];let o=currentChoices(book.scenes[id]);if(!o.length)break;history.push((o.find(x=>['021','030','035','036','195','164','168'].includes(x.to))||o[rnd(o.length)]).to)}
}
})()`))
