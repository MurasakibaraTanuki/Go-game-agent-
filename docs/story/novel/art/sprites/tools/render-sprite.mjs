/* Export any assembled appearance as an individual transparent PNG.
 * node tools/render-sprite.mjs rin default-crossed happy /tmp/rin.png
 */
import fs from 'node:fs';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
import {createRequire} from 'node:module';
import {execFileSync} from 'node:child_process';
const root=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'..');
const require=createRequire(import.meta.url);
const runtime=require(path.join(root,'runtime.js'));
const [character,body,emotion,out]=process.argv.slice(2);
if(!out)throw Error('Usage: render-sprite.mjs CHARACTER BODY EMOTION OUTPUT.png');
const manifest=JSON.parse(fs.readFileSync(path.join(root,'manifest.json'),'utf8'));
const sprite=runtime.resolve(manifest,{character,body,emotion});
const geom=([x,y])=>`${x>=0?'+':''}${x}${y>=0?'+':''}${y}`;
const args=['-size',sprite.canvas.join('x'),'xc:none'];
for(const l of sprite.layers)args.push(path.join(root,l.file),'-geometry',geom(l.position),'-composite');
args.push('-define','png:color-type=6',out);
execFileSync('magick',args);
console.log(out);
