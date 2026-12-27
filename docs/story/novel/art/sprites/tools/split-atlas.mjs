#!/usr/bin/env node
// Asset extraction: no generative redrawing. ImageMagick crops alpha-isolated artwork,
// normalizes dimensions and creates test composites. Source images remain unmodified.
import fs from 'node:fs';
import path from 'node:path';
import {execFileSync} from 'node:child_process';
import {fileURLToPath} from 'node:url';
const root=path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const id=process.argv[2], src=process.argv[3];
if(!id||!src)throw Error('Usage: node tools/split-atlas.mjs CHARACTER SOURCE.png');
const cfg=JSON.parse(fs.readFileSync(path.join(root,'tools/config.json'),'utf8'))[id];
if(!cfg) throw Error('Unknown character '+id);
const mag=(args,opts={})=>execFileSync('magick',args,{maxBuffer:40*1024*1024,...opts});
const [W,H]=mag(['identify','-format','%w %h',src],{encoding:'utf8'}).trim().split(' ').map(Number);
const channels=mag(['identify','-format','%[channels] %[opaque]',src],{encoding:'utf8'}).trim();
if(!channels.endsWith('False'))throw Error('No real transparency: '+channels);
const raw=mag([src,'-alpha','on','-depth','8','rgba:-']);
if(raw.length!==W*H*4)throw Error('Unexpected source buffer');
const pixel=(x,y)=>{const i=4*(y*W+x);return raw.subarray(i,i+4)};
const mask=(x,y)=>pixel(x,y)[3]>=128;
const skin=(x,y)=>{const [r,g,b,a]=pixel(x,y);return a>=128&&r>=145&&g>=85&&r-g>=12&&r-b>=28&&g-b>=7&&g>r*0.48};
const cc=mag([src,'-alpha','extract','-threshold','50%','-define','connected-components:verbose=true','-connected-components','8','null:'],{encoding:'utf8'});
const comps=cc.split('\n').flatMap(l=>{const m=l.match(/^\s*(\d+):\s+(\d+)x(\d+)\+(\d+)\+(\d+)\s+[\d.,]+\s+(\d+)\s+srgb\(255,255,255\)/);if(!m)return[];const [,i,w,h,x,y,area]=m.map(Number);return area>4000&&w>55&&h>90?[{i,w,h,x,y,area}]:[]});
const sorted=[...comps].sort((a,b)=>a.y-b.y);
const heads=sorted.slice(0,6).sort((a,b)=>a.x-b.x);
const bodies=sorted.slice(6).sort((a,b)=>a.x-b.x);
if(heads.length!==6||bodies.length!==6||Math.max(...heads.map(c=>c.y+c.h))>Math.min(...bodies.map(c=>c.y)))throw Error('Expected 6 separate heads above 6 separate bodies; got '+heads.length+' and '+bodies.length+'\n'+cc);
const median=a=>{const s=[...a].sort((a,b)=>a-b);return s[(s.length-1)>>1]};
function headAttach(c,i){
 if(cfg.headAnchors?.[i])return cfg.headAnchors[i];
 // Lowest sufficiently wide skin stripe: neck, not long hair/braid.
 for(let j=c.h-1;j>=Math.floor(c.h*.48);j--){
   const xs=[];for(let x=0;x<c.w;x++)if(skin(c.x+x,c.y+j))xs.push(x);
   if(xs.length>=8){return [Math.round(median(xs)),Math.min(j+2,c.h-1)];}
 }
 return [Math.round(c.w/2),c.h-1];
}
function bodyAttach(c,i){
 if(cfg.bodyAnchors?.[i])return cfg.bodyAnchors[i];
 // Inspect the central area of the top 12% of each body; prefer neck skin over
 // an unrelated accessory, shoulder or scarf. A turtleneck may expose none.
 const left=Math.floor(c.w*.23),right=Math.ceil(c.w*.77),maxY=Math.round(c.h*.12);
 for(let y=0;y<maxY;y++){
  const xs=[];for(let x=left;x<right;x++)if(skin(c.x+x,c.y+y))xs.push(x);
  if(xs.length>=8){ // take first few rows of neck to stabilize x.
    const xx=[];for(let q=y;q<Math.min(y+5,maxY);q++)for(let x=left;x<right;x++)if(skin(c.x+x,c.y+q))xx.push(x);
    return [Math.round(median(xx)),Math.max(0,y-1)];
  }
 }
 for(let y=0;y<maxY;y++){
  const xs=[];for(let x=left;x<right;x++)if(mask(c.x+x,c.y+y))xs.push(x);
  if(xs.length>=12)return [Math.round(median(xs)),y];
 }
 return [Math.round(c.w/2),0];
}
const hA=heads.map(headAttach), bA=bodies.map(bodyAttach);
const stand=bodies.filter((_,i)=>cfg.bodies[i].pose!=='seated').map(c=>c.h);
const bodyScale=620/median(stand),headScale=(cfg.headHeight||124)/median(hA.map(a=>a[1]));
const dest=path.join(root,id);
for(const d of ['heads','bodies'])fs.mkdirSync(path.join(dest,d),{recursive:true});
fs.mkdirSync(path.join(root,'source'),{recursive:true});
fs.mkdirSync(path.join(root,'qa'),{recursive:true});
const stored=path.join(root,'source',id+'.png');
if(path.resolve(src)!==stored)fs.copyFileSync(src,stored);
const emotions=['neutral','happy','focused','annoyed','sad','bashful'];
const emoLabels=['Спокойствие','Радость','Сосредоточенность','Недовольство','Грусть','Смущение'];
const renderCrop=(c,scale,file)=>{
 const w=Math.round(c.w*scale),h=Math.round(c.h*scale);
 const crop=`${c.w}x${c.h}+${c.x}+${c.y}`;
 const overlaps=comps.some(d=>d.i!==c.i&&c.x<d.x+d.w&&c.x+c.w>d.x&&c.y<d.y+d.h&&c.y+c.h>d.y);
 const extract=[src,'-crop',crop,'+repage','-channel','A','-threshold','50%','+channel'];
 // Intersect the original alpha with the connected component when bounding
 // rectangles overlap; otherwise an unrelated hand can leak into the crop.
 if(overlaps)extract.push('(',src,'-alpha','extract','-threshold','50%','-define',`connected-components:keep=${c.i}`,'-define','connected-components:mean-color=true','-connected-components','8','-crop',crop,'+repage','-alpha','copy',')','-compose','DstIn','-composite');
 mag([...extract,'-filter','point','-resize',`${w}x${h}!`,'-define','png:color-type=6',file]);
 return [w,h];
};
const manifest={id,name:cfg.name,canvas:[512,800],floor:780,source:'source/'+id+'.png',headScale,bodyScale,heads:{},bodies:{}};
for(let i=0;i<6;i++){
 const e=emotions[i],png=path.join(dest,'heads',e+'.png'),[w,h]=renderCrop(heads[i],headScale,png);
 const [x,y]=hA[i].map(v=>Math.round(v*headScale));
 manifest.heads[e]={label:id==='mori'&&i===5?'Мягкая улыбка':emoLabels[i],file:id+'/heads/'+e+'.png',size:[w,h],anchor:[x,y]};
}
for(let i=0;i<6;i++){
 const b=cfg.bodies[i],png=path.join(dest,'bodies',b.id+'.png'),[w,h]=renderCrop(bodies[i],bodyScale,png);
 const [neckX,neckY]=bA[i].map(v=>Math.round(v*bodyScale));
 const x=256-neckX,y=780-h;const overlap=cfg.overlap?.[i]??8;
 manifest.bodies[b.id]={outfit:b.outfit,pose:b.pose,label:b.label,file:id+'/bodies/'+b.id+'.png',size:[w,h],position:[x,y],headAnchor:[x+neckX,y+neckY+overlap]};
}
fs.writeFileSync(path.join(dest,'manifest.json'),JSON.stringify(manifest,null,2)+'\n');
// Build six actual assembled previews at full resolution, then downsize contact sheet.
const q=path.join(root,'qa'),tmp=fs.mkdtempSync('/tmp/novel-sprite-');
try{
 const variants=Object.values(manifest.bodies);
 const frames=variants.map((b,i)=>{
  const h=manifest.heads[emotions[i]],d=path.join(tmp,i+'.png');
  const bx=b.position[0],by=b.position[1],hx=b.headAnchor[0]-h.anchor[0],hy=b.headAnchor[1]-h.anchor[1];
  const geom=(x,y)=>`${x>=0?'+':''}${x}${y>=0?'+':''}${y}`;
  mag(['-size','512x800','xc:#e7e0d4',path.join(root,b.file),'-geometry',geom(bx,by),'-composite',path.join(root,h.file),'-geometry',geom(hx,hy),'-composite','-filter','point','-resize','256x400',d]);return d;
 });
 mag([...frames,'+append',path.join(q,id+'.png')]);
}finally{fs.rmSync(tmp,{recursive:true,force:true});}
console.log(JSON.stringify({id,heads:heads.map((c,i)=>({box:[c.x,c.y,c.w,c.h],anchor:hA[i]})),bodies:bodies.map((c,i)=>({box:[c.x,c.y,c.w,c.h],anchor:bA[i]})),headScale,bodyScale}));
