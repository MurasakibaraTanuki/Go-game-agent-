import fs from 'node:fs';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
import {createRequire} from 'node:module';
import {execFileSync} from 'node:child_process';
import assert from 'node:assert/strict';
const root=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'..');
const runtime=createRequire(import.meta.url)(path.join(root,'runtime.js'));
const manifest=JSON.parse(fs.readFileSync(path.join(root,'manifest.json'),'utf8'));
assert.equal(Object.keys(manifest.characters).length,9);
const masks=new Map();
let combos=0,layers=0,minIntersection=Infinity,maxIntersection=0;
for(const [id,c] of Object.entries(manifest.characters)){
 assert.equal(Object.keys(c.heads).length,6);assert.equal(Object.keys(c.bodies).length,6);
 for(const l of [...Object.values(c.heads),...Object.values(c.bodies)]){
  const full=path.join(root,l.file);
  const header=execFileSync('magick',['identify','-format','%w %h %[channels] %[opaque]',full],{encoding:'utf8'}).trim().split(' ');
  assert.equal(+header[0],l.size[0],l.file);assert.equal(+header[1],l.size[1],l.file);assert.equal(header.at(-1),'False',l.file+' missing alpha');
  const mask=execFileSync('magick',[full,'-alpha','extract','-depth','8','gray:-'],{maxBuffer:5*1024*1024});
  assert.equal(mask.length,l.size[0]*l.size[1],l.file);
  assert(mask.includes(0)&&mask.includes(255),l.file+' empty or opaque');
  assert(mask.every(x=>x===0||x===255),l.file+' unintended semitransparency');
  masks.set(l.file,mask);layers++;
 }
 for(const body of Object.keys(c.bodies))for(const emotion of Object.keys(c.heads)){
  const sp=runtime.resolve(manifest,{character:id,body,emotion});
  assert.equal(sp.layers.length,2);
  for(const l of sp.layers){
   const [x,y]=l.position,[w,h]=l.size;
   assert(x>=0&&y>=0&&x+w<=sp.canvas[0]&&y+h<=sp.canvas[1],id+'/'+body+'/'+emotion+' clips '+l.file);
  }
  const [b,h]=sp.layers,[bx,by]=b.position,[hx,hy]=h.position,[bw,bh]=b.size,[hw,hh]=h.size;
  assert.equal(by+bh,c.floor,'Floor misalignment '+body);
  const bm=masks.get(b.file),hm=masks.get(h.file);
  let n=0;
  for(let y=Math.max(by,hy);y<Math.min(by+bh,hy+hh);y++)for(let x=Math.max(bx,hx);x<Math.min(bx+bw,hx+hw);x++){
   if(bm[(y-by)*bw+x-bx]&&hm[(y-hy)*hw+x-hx])n++;
  }
  assert(n>=15,id+'/'+body+'/'+emotion+' detached head: overlap '+n);
  combos++;minIntersection=Math.min(minIntersection,n);maxIntersection=Math.max(maxIntersection,n);
 }
 const first=Object.entries(c.bodies)[0];assert.equal(runtime.resolve(manifest,{character:id,outfit:first[1].outfit,pose:first[1].pose}).body,first[0]);
 console.log(id+': 12 alpha layers, all 36 compositions within canvas and connected');
}
assert.throws(()=>runtime.resolve(manifest,{character:'rin',outfit:'winter',pose:'seated'}),/Unsupported/);
const result={characters:Object.keys(manifest.characters).length,transparentLayers:layers,combinations:combos,checks:['file existence','size','binary alpha','canvas bounds','shared floor','head/body mask overlap','unsupported outfit/pose rejected'],minHeadBodyOverlapPixels:minIntersection,maxHeadBodyOverlapPixels:maxIntersection};
const whole=path.join(root,'assembled');
if(fs.existsSync(whole)){
 let n=0;for(const [id,c] of Object.entries(manifest.characters)){
  const bodyIds=Object.keys(c.bodies),names=new Set([...bodyIds.map(k=>k+'--neutral.png'),...Object.keys(c.heads).map(k=>bodyIds[0]+'--'+k+'.png')]);
  const dir=path.join(whole,id);assert.equal(fs.readdirSync(dir).length,names.size);
  for(const f of names){const header=execFileSync('magick',['identify','-format','%w %h %[opaque]',path.join(dir,f)],{encoding:'utf8'});assert.equal(header,'512 800 False',f);n++;}
 }
 result.assembledTransparentPNGs=n;
}
execFileSync(process.execPath,[path.join(root,'tools/test-preview.mjs')],{stdio:'inherit'});
result.previewControlCombinations=combos;result.previewTest='DOM harness, browser layout not verified';
fs.writeFileSync(path.join(root,'validation.json'),JSON.stringify(result,null,2)+'\n');console.log(result);
