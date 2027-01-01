import fs from 'node:fs';
const here=new URL('./',import.meta.url);
let body='',count=0,groups=[];
const rows=[
 {y:271,x:57,dx:78,rx:7.1,ry:3.7},
 {y:342,x:50,dx:86,rx:8.0,ry:4.3},
 {y:435,x:45,dx:93,rx:9.0,ry:5.1}
];
// 2 + 3 + 3 + 2 in distinct visible positions, six groups per row.
const shape=[[ -.55,-1.65],[ .55,-1.65],[-1.07,-.55],[0,-.55],[1.07,-.55],[-1.07,.55],[0,.55],[1.07,.55],[-.55,1.65],[.55,1.65]];
const f=x=>Number(x.toFixed(2));
for(let row=0;row<3;row++){
 const a=rows[row];
 for(let j=0;j<6;j++){
  const id=row*6+j+1,cx=a.x+j*a.dx,cy=a.y;
  let layer='';
  groups.push({id,row:row+1,column:j+1,stones:10});
  for(let i=0;i<shape.length;i++){
   const [xx,yy]=shape[i];
   const x=cx+xx*a.rx*2.0+(Math.sin(id*19+i*3)*.47),y=cy+yy*a.ry*2.0+(Math.cos(id*17+i*4)*.35);
   layer+=`<ellipse cx="${f(x+1.5)}" cy="${f(y+1.8)}" rx="${f(a.rx*1.05)}" ry="${f(a.ry*1.08)}" fill="#3a2015" opacity=".46"/><ellipse data-stone="${++count}" cx="${f(x)}" cy="${f(y)}" rx="${a.rx}" ry="${a.ry}" fill="url(#black)" stroke="#181317" stroke-width=".75"/><ellipse cx="${f(x-a.rx*.25)}" cy="${f(y-a.ry*.3)}" rx="${f(a.rx*.24)}" ry="${f(a.ry*.17)}" fill="#a77a50" opacity=".45"/>`;
  }
  body+=`<g id="group-${id}">${layer}</g>`;
 }
}
if(count!==180||groups.length!==18)throw Error('Wrong stone count');
const svg=`<svg xmlns="http://www.w3.org/2000/svg" width="764" height="508" viewBox="0 0 764 508"><defs><radialGradient id="black" cx=".28" cy=".2" r=".8"><stop stop-color="#665044"/><stop offset=".26" stop-color="#37302d"/><stop offset=".78" stop-color="#211b1d"/><stop offset="1" stop-color="#151116"/></radialGradient></defs>${body}</svg>`;
fs.writeFileSync(new URL('stone-count.svg',here),svg);fs.writeFileSync(new URL('stone-count.json',here),JSON.stringify({total:count,layout:'3 rows × 6 groups × 10 stones',groups},null,2)+'\n');
