import fs from 'node:fs';
const here=new URL('./',import.meta.url);
const f=n=>Number(n.toFixed(3));
function projector(q){
 const [[x0,y0],[x1,y1],[x2,y2],[x3,y3]]=q;
 const dx1=x1-x2,dx2=x3-x2,dx3=x0-x1+x2-x3;
 const dy1=y1-y2,dy2=y3-y2,dy3=y0-y1+y2-y3;
 const det=dx1*dy2-dx2*dy1;
 const g=(dx3*dy2-dx2*dy3)/det,h=(dx1*dy3-dx3*dy1)/det;
 const a=x1-x0+g*x1,b=x3-x0+h*x3,d=y1-y0+g*y1,e=y3-y0+h*y3;
 return (u,v)=>[(a*u+b*v+x0)/(g*u+h*v+1),(d*u+e*v+y0)/(g*u+h*v+1)];
}
function render(name,quad,rows,stroke){
 const project=projector(quad);
 const p=(x,y)=>project(.055+.89*x/18,.055+.89*y/18);
 const path=(s,t)=>`<path d="M${f(s[0])} ${f(s[1])} L${f(t[0])} ${f(t[1])}"/>`;
 let grid='',stars='',stones='';
 for(let i=0;i<19;i++)grid+=path(p(i,0),p(i,18))+path(p(0,i),p(18,i));
 for(const x of [3,9,15])for(const y of [3,9,15]){
  const c=p(x,y),r=p(x+.12,y),s=p(x,y+.12);
  stars+=`<ellipse cx="${f(c[0])}" cy="${f(c[1])}" rx="${f(Math.max(.25,Math.hypot(r[0]-c[0],r[1]-c[1])))}" ry="${f(Math.max(.2,Math.hypot(s[0]-c[0],s[1]-c[1])))}" fill="#5c341c"/>`
 }
 if(rows){
  if(rows.length!==19||rows.some(r=>r.length!==19))throw new Error('bad row dimensions');
  for(let y=0;y<19;y++)for(let x=0;x<19;x++){
   const color=rows[y][x];if(color==='.')continue;
   const c=p(x,y),r=p(x+.46,y),s=p(x,y+.46);
   const rx=Math.hypot(r[0]-c[0],r[1]-c[1]),ry=Math.max(rx*.22,Math.hypot(s[0]-c[0],s[1]-c[1]));
   stones+=`<g data-coordinate="${x},${y}" data-color="${color}"><ellipse cx="${f(c[0]+.3)}" cy="${f(c[1]+ry*.38)}" rx="${f(rx*1.03)}" ry="${f(ry*1.03)}" fill="#302013" opacity=".62"/><ellipse cx="${f(c[0])}" cy="${f(c[1])}" rx="${f(rx)}" ry="${f(ry)}" stroke="${color==='B'?'#1b1512':'#725b43'}" stroke-width=".4" fill="url(#${color})"/></g>`;
  }
 }
 if((grid.match(/<path /g)||[]).length!==38)throw new Error('grid line count');
 fs.writeFileSync(new URL(name+'.svg',here),`<svg xmlns="http://www.w3.org/2000/svg" width="764" height="508" viewBox="0 0 764 508"><defs><radialGradient id="B" cx=".34" cy=".2" r=".9"><stop stop-color="#615346"/><stop offset="1" stop-color="#231811"/></radialGradient><radialGradient id="W" cx=".38" cy=".25" r=".9"><stop stop-color="#f0e1c0"/><stop offset="1" stop-color="#c4a985"/></radialGradient></defs><g fill="none" stroke="#714322" stroke-width="${stroke}" opacity=".98">${grid}</g>${stars}${stones}</svg>`);
}
render('ninth-board',[[458,293],[579,297],[534,326],[397,318]],null,.70);
// Memory board: added once the actual source plate has been inspected.
const position=JSON.parse(fs.readFileSync(new URL('raincoat-position.json',here),'utf8'));
render('raincoat-leaving',[[297,285],[628,307],[555,430],[80,371]],position.rows,1.16);
