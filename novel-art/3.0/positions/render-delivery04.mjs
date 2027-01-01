import fs from 'node:fs';
const here=new URL('./',import.meta.url),data=JSON.parse(fs.readFileSync(new URL('delivery04-positions.json',here),'utf8'));
const f=n=>Number(n.toFixed(3));
const blank=n=>Array.from({length:n},()=>Array(n).fill('.'));
const neighbors=(n,x,y)=>[[x-1,y],[x+1,y],[x,y-1],[x,y+1]].filter(([i,j])=>i>=0&&j>=0&&i<n&&j<n);
function group(board,x,y){
 const n=board.length,color=board[y][x],seen=new Set([x+','+y]),lib=new Set(),queue=[[x,y]];
 while(queue.length){const [i,j]=queue.pop();for(const [u,v] of neighbors(n,i,j)){
  const k=u+','+v;
  if(board[v][u]==='.')lib.add(k);
  else if(board[v][u]===color&&!seen.has(k)){seen.add(k);queue.push([u,v])}
 }}
 return {stones:[...seen],liberties:[...lib]};
}
function fromMoves(o){
 const b=blank(o.size);
 for(let i=0;i<o.moves.length;i++){
  const [c,x,y]=o.moves[i];if(c!==(i%2?'W':'B')||b[y][x]!=='.')throw Error('illegal move '+i);
  b[y][x]=c;
  for(const [u,v] of neighbors(o.size,x,y))if(b[v][u]!==c&&b[v][u]!=='.'){const g=group(b,u,v);if(!g.liberties.length){for(const st of g.stones){const [k,l]=st.split(',').map(Number);b[l][k]='.'}}}
  if(!group(b,x,y).liberties.length)throw Error('suicide at '+i);
 }
 return b;
}
const note=fromMoves(data.noteNine),rin=fromMoves(data.rinThree),fold=blank(9);
for(let y=0;y<6;y++)for(let x=0;x<6;x++)fold[y][x]=data.foldingBoardAlive.corner[y][x];
for(const [start,lib,color] of [[data.rinThree.blackGroupStart,data.rinThree.blackGroupLiberty,'B'],[data.rinThree.whiteGroupStart,data.rinThree.whiteGroupLiberty,'W']]){
 const g=group(rin,...start);
 if(g.stones.length!==3||g.liberties.length!==1||g.liberties[0]!==lib.join(','))throw Error('atari mismatch '+color);
}
function projector(q){
 const [[x0,y0],[x1,y1],[x2,y2],[x3,y3]]=q;
 const dx1=x1-x2,dx2=x3-x2,dx3=x0-x1+x2-x3,dy1=y1-y2,dy2=y3-y2,dy3=y0-y1+y2-y3;
 const det=dx1*dy2-dx2*dy1,g=(dx3*dy2-dx2*dy3)/det,h=(dx1*dy3-dx3*dy1)/det;
 const a=x1-x0+g*x1,b=x3-x0+h*x3,d=y1-y0+g*y1,e=y3-y0+h*y3;
 return (u,v)=>[(a*u+b*v+x0)/(g*u+h*v+1),(d*u+e*v+y0)/(g*u+h*v+1)];
}
function render(name,quad,board,opt={}){
 const n=board.length,proj=projector(quad),m=opt.margin??.058;
 const p=(x,y)=>proj(m+(1-2*m)*x/(n-1),m+(1-2*m)*y/(n-1));
 const line=(a,b)=>`<path d="M${f(a[0])} ${f(a[1])} L${f(b[0])} ${f(b[1])}"/>`;
 let grid='',spots='',pieces='';
 for(let i=0;i<n;i++)grid+=line(p(i,0),p(i,n-1))+line(p(0,i),p(n-1,i));
 if((grid.match(/<path /g)||[]).length!==2*n)throw Error('grid lines');
 const stars=n===19?[3,9,15]:[2,4,6];
 if(n===19||!opt.pencil)for(const x of stars)for(const y of stars){
  if(n===9&&((x===4)!==(y===4)))continue;
  const c=p(x,y),r=p(x+.09,y),s=p(x,y+.09);
  spots+=`<ellipse cx="${f(c[0])}" cy="${f(c[1])}" rx="${f(Math.hypot(r[0]-c[0],r[1]-c[1]))}" ry="${f(Math.hypot(s[0]-c[0],s[1]-c[1]))}" fill="#573721"/>`
 }
 for(let y=0;y<n;y++)for(let x=0;x<n;x++){
  const col=board[y][x];if(col==='.')continue;
  const c=p(x,y),r=p(x+.445,y),s=p(x,y+.445),rx=Math.hypot(r[0]-c[0],r[1]-c[1]),ry=Math.max(rx*.22,Math.hypot(s[0]-c[0],s[1]-c[1]));
  if(opt.pencil){
   const isLast=opt.last?.[0]===x&&opt.last?.[1]===y;
   pieces+=`<g data-color="${col}" data-coordinate="${x},${y}"><ellipse cx="${f(c[0])}" cy="${f(c[1])}" rx="${f(rx*.88)}" ry="${f(ry*.88)}" stroke="#65503b" stroke-width="1.25" fill="${col==='B'?'#69523c':'#dcc8a4'}" opacity=".91"/>${isLast?`<ellipse cx="${f(c[0]+1)}" cy="${f(c[1]-1)}" rx="${f(rx*1.48)}" ry="${f(ry*1.36)}" fill="none" stroke="#634a37" stroke-width="1.7" transform="rotate(-5 ${c[0]} ${c[1]})" data-last-white="true"/>`:''}</g>`;
  }else pieces+=`<g data-color="${col}" data-coordinate="${x},${y}"><ellipse cx="${f(c[0]+.6)}" cy="${f(c[1]+ry*.32)}" rx="${f(rx*1.02)}" ry="${f(ry*1.03)}" fill="#39291c" opacity=".55"/><ellipse cx="${f(c[0])}" cy="${f(c[1])}" rx="${f(rx)}" ry="${f(ry)}" fill="url(#${col})" stroke="${col==='B'?'#251a15':'#7f6345'}" stroke-width=".55"/></g>`;
 }
 const mask=opt.mask?.length?`<mask id="occlusions" maskUnits="userSpaceOnUse"><rect width="764" height="508" fill="white"/>${opt.mask.map(t=>`<polygon points="${t}" fill="black"/>`).join('')}</mask>`:'';
 fs.writeFileSync(new URL(name+'.svg',here),`<svg xmlns="http://www.w3.org/2000/svg" width="764" height="508" viewBox="0 0 764 508"><defs><radialGradient id="B" cx=".3" cy=".22" r=".85"><stop stop-color="#615344"/><stop offset="1" stop-color="#17120f"/></radialGradient><radialGradient id="W" cx=".35" cy=".22" r=".9"><stop stop-color="#fff1d1"/><stop offset="1" stop-color="#cbb48d"/></radialGradient>${mask}</defs><g ${mask?'mask="url(#occlusions)"':''}><g stroke="${opt.pencil?'#796044':'#75441d'}" stroke-width="${opt.stroke??1.1}" opacity=".92" fill="none">${grid}</g>${spots}${pieces}</g></svg>`);
 console.log(name,'grid',n,'B',board.flat().filter(c=>c==='B').length,'W',board.flat().filter(c=>c==='W').length);
}
render('note-nine',[[242,157],[505,167],[475,422],[211,408]],note,{pencil:true,margin:0.03,last:data.noteNine.lastWhite,stroke:1.2});
render('rin-three',[[108,59],[570,59],[638,413],[27,413]],rin,{stroke:1.24});
render('folding-board-alive',[[119,159],[590,159],[681,455],[43,455]],fold,{stroke:1.22,margin:.16,mask:['348,166 368,166 368,184 348,184','348,423 371,423 371,449 348,449']});
// No specified position for the school notice: reuse the legal eight-move diagram
// from noteNine, but do not circle the last move in the generic poster.
render('sota-poster',[[431,204],[526,204],[526,299],[431,299]],note,{pencil:true,margin:.025,stroke:.72});
render('who-waits',[[133,220],[608,220],[720,424],[33,424]],blank(19),{stroke:1.1,margin:.053,mask:['274,209 474,213 496,311 460,329 251,326']});
