/* 2.24: verify paragraph order in the reader and all four combinations in scene 502. */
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
const r=reader();
console.log(r.run(`(()=>{
let z=20261227;const rnd=n=>{z=(Math.imul(z,1664525)+1013904223)>>>0;return Math.floor(z/4294967296*n)};
let count={};
for(let k=0;k<3000;k++){
 seed=Math.imul(k+1,2654435761)>>>0;history=['001'];
 for(;;){
 const id=here();
 if(id==='502'){
 render();let t=el('story').children.map(p=>p.textContent).join(' '), train=history.includes('500'), mio=history.includes('076');
 let a=t.indexOf('Семь минут туда'),b=t.indexOf('Пять поездов'),reply=t.indexOf('Встречаю, наверное');
 if(train===history.includes('501')||train!==(a>=0)||train===(b>=0)||reply<=Math.max(a,b)||mio!==t.includes('Не отправил')||!history.includes('499'))throw Error('502 '+history);
 let key=(train?'500':'501')+(mio?' + 076':'');count[key]=(count[key]||0)+1;
 }
 let o=currentChoices(book.scenes[id]);if(!o.length)break;history.push(o[rnd(o.length)].to)
 }
}
if(Object.keys(count).length!==4)throw Error('four combinations required');
return count
})()`));
