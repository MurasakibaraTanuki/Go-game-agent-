// Produce convenient complete PNGs, without mutating the modular layer files.
// The runtime/CLI can render any of the remaining combinations on demand.
import fs from 'node:fs';
import path from 'node:path';
import {createRequire} from 'node:module';
import {fileURLToPath} from 'node:url';
import {execFileSync} from 'node:child_process';
const root=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'..');
const runtime=createRequire(import.meta.url)(path.join(root,'runtime.js'));
const manifest=JSON.parse(fs.readFileSync(path.join(root,'manifest.json'),'utf8'));
let count=0;
const geom=([x,y])=>`${x>=0?'+':''}${x}${y>=0?'+':''}${y}`;
for(const [id,c] of Object.entries(manifest.characters)){
 const ids=Object.keys(c.bodies), defaultBody=ids[0];
 const states=ids.map(body=>({character:id,body,emotion:'neutral'}));
 for(const emotion of Object.keys(c.heads).filter(k=>k!=='neutral'))states.push({character:id,body:defaultBody,emotion});
 const dir=path.join(root,'assembled',id);fs.mkdirSync(dir,{recursive:true});
 for(const state of states){
  const sp=runtime.resolve(manifest,state),args=['-size',sp.canvas.join('x'),'xc:none'];
  for(const l of sp.layers)args.push(path.join(root,l.file),'-geometry',geom(l.position),'-composite');
  args.push('-define','png:color-type=6',path.join(dir,state.body+'--'+state.emotion+'.png'));
  execFileSync('magick',args);count++;
 }
}
console.log('Ready-to-use transparent assembled PNGs:',count);
