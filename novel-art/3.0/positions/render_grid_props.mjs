import fs from 'node:fs';
const here=new URL('./',import.meta.url);
const clamp=n=>Number(n.toFixed(3));
// Project a unit square into a quadrilateral with the perspective homography.
function projector(q){
 const [[x0,y0],[x1,y1],[x2,y2],[x3,y3]]=q;
 const dx1=x1-x2,dx2=x3-x2,dx3=x0-x1+x2-x3;
 const dy1=y1-y2,dy2=y3-y2,dy3=y0-y1+y2-y3;
 const den=dx1*dy2-dx2*dy1;
 const g=(dx3*dy2-dx2*dy3)/den,h=(dx1*dy3-dx3*dy1)/den;
 const a=x1-x0+g*x1,b=x3-x0+h*x3,d=y1-y0+g*y1,e=y3-y0+h*y3;
 return (u,v)=>[(a*u+b*v+x0)/(g*u+h*v+1),(d*u+e*v+y0)/(g*u+h*v+1)];
}
function draw(name,quad,stroke,maskPolys=[]){
 const projection=projector(quad);
 const p=(x,y)=>projection(.06+.88*x/18,.06+.88*y/18);
 let body='';
 const line=(f,t)=>`<path d="M${clamp(f[0])} ${clamp(f[1])} L${clamp(t[0])} ${clamp(t[1])}"/>`;
 for(let i=0;i<19;i++){body+=line(p(i,0),p(i,18));body+=line(p(0,i),p(18,i));}
 let spots='';
 for(const x of [3,9,15])for(const y of [3,9,15]){
  const [cx,cy]=p(x,y),[rx,ry]=p(x+1,y+1);
  spots+=`<ellipse cx="${clamp(cx)}" cy="${clamp(cy)}" rx="${clamp(Math.abs(rx-cx)*.12)}" ry="${clamp(Math.abs(ry-cy)*.12)}" fill="#704524" opacity=".9"/>`;
 }
 const defs=maskPolys.length?`<defs><mask id="notes" maskUnits="userSpaceOnUse"><rect width="764" height="508" fill="white"/>${maskPolys.map(points=>`<polygon points="${points}" fill="black"/>`).join('')}</mask></defs>`:'';
 const svg=`<svg xmlns="http://www.w3.org/2000/svg" width="764" height="508" viewBox="0 0 764 508">${defs}<g ${defs?'mask="url(#notes)"':''}><g fill="none" stroke="#78451f" stroke-width="${stroke}" opacity=".88">${body}</g>${spots}</g></svg>`;
 fs.writeFileSync(new URL(name+'.svg',here),svg);
 if ((svg.match(/<path /g)||[]).length!==38) throw new Error(name+' grid');
}
draw('tanabe-window-v2',[[282,255],[380,255],[362,278],[246,278]],.49);
draw('tanabe-inside-v2',[[405,190],[483,190],[496,205],[392,205]],.40);
draw('tanabe-inside-board-v2',[[350,317],[497,317],[529,376],[317,376]],.90);
draw('four-notes',[[187,29],[568,29],[619,361],[141,361]],1.33,[
 '214,80 325,54 346,100 227,130',
 '447,88 547,106 539,155 433,137',
 '218,198 335,172 349,223 228,251',
 '433,263 553,237 570,287 445,315']);
