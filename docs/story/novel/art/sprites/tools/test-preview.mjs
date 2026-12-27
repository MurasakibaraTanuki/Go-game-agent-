// Tests the offline viewer's actual script against a small DOM harness.
// Does not claim visual/CSS verification in a real browser.
import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import assert from 'node:assert/strict';
import {fileURLToPath} from 'node:url';
const root=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'..');
const ids=['stage','sprite','character','outfit','pose','emotion','background','status','headLink','bodyLink','atlasLink','state','copy'];
class Node {
  constructor(tag='div',value=''){this.tag=tag;this.value=value;this.children=[];this.style={};this.dataset={};this.handlers={};this.textContent='';}
  replaceChildren(...nodes){this.children=nodes.flatMap(n=>n.tag==='fragment'?n.children:[n]);if(this.tag==='select')this.value=this.children[0]?.value||'';}
  append(n){this.children.push(n)}
  addEventListener(k,fn){this.handlers[k]=fn}
  setAttribute(k,v){this[k]=v}
  change(value){assert(this.children.some(n=>n.value===value),'Unknown select option '+value);this.value=value;this.handlers.change?.();}
}
const el=Object.fromEntries(ids.map(id=>[id,new Node(['character','outfit','pose','emotion','background'].includes(id)?'select':'div')]));
const document={getElementById:id=>el[id],createDocumentFragment:()=>new Node('fragment'),createElement:tag=>new Node(tag)};
el.sprite.ownerDocument=document;
const ctx=vm.createContext({console,document,Option:class{constructor(text,value){this.text=text;this.value=value}},navigator:{clipboard:{writeText:async()=>{}}}});
ctx.window=ctx;
for(const file of ['manifest.js','runtime.js'])vm.runInContext(fs.readFileSync(path.join(root,file),'utf8'),ctx,{filename:file});
const html=fs.readFileSync(path.join(root,'preview.html'),'utf8');
const script=[...html.matchAll(/<script>([\s\S]*?)<\/script>/g)].at(-1)[1];
vm.runInContext(script,ctx,{filename:'preview.html'});
const manifest=ctx.SEVENTH_BOARD_SPRITES;
let switches=0;
for(const [id,c] of Object.entries(manifest.characters)){
 el.character.change(id);
 for(const outfit of new Set(Object.values(c.bodies).map(b=>b.outfit))){
  el.outfit.change(outfit);
  for(const body of Object.keys(c.bodies).filter(k=>c.bodies[k].outfit===outfit)){
   el.pose.change(body);
   for(const emotion of Object.keys(c.heads)){
    el.emotion.change(emotion);
    const s=JSON.parse(el.state.textContent);assert.equal(s.character,id);assert.equal(s.body,body);assert.equal(s.emotion,emotion);
    assert.equal(el.sprite.children.length,2);
    assert.equal(el.sprite.children[0].src,c.bodies[body].file);
    assert.equal(el.sprite.children[1].src,c.heads[emotion].file);
    assert(fs.existsSync(path.join(root,el.bodyLink.href)));assert(fs.existsSync(path.join(root,el.headLink.href)));switches++;
   }
  }
 }
}
assert.equal(switches,324);console.log('Preview script and all '+switches+' control combinations passed (DOM harness, no browser layout test).');
