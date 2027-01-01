import fs from 'node:fs';
const here = new URL('./', import.meta.url);
const full = [
  '.........',
  '.........',
  '.........',
  '.........',
  'WWWW.....',
  'BBBWW....',
  'BBBBW....',
  'WW.BWW...',
  'WWWBBW...'
];
const after = [
  '.........',
  '.........',
  '.........',
  '.........',
  'WWWW.....',
  'BBBWW....',
  'BBBBW....',
  '..BBWW...',
  '...BBW...'
];
// Coordinates follow author SGF: x from the left, y from the top.
// Six: a verified 9x9 life problem from the author's problems.json.
const six = [
  '..WBW....',
  '...BW....',
  'BBBWW....',
  'WWWW W....'.replaceAll(' ',''),
  '.........','.........','.........','.........','.........'
];
const variation = [[2,1,1],[0,0,2],[1,0,3],[0,1,4]];
if ([...full,...after,...six].some(r=>r.length!==9)) throw new Error('Bad board width');
const count = rows => Object.fromEntries(['B','W'].map(s=>[s,rows.join('').split(s).length-1]));
if (count(full).B!==10 || count(full).W!==15 || count(after).B!==11 || count(after).W!==10) throw new Error('Diagram count mismatch');
for(let y=0;y<9;y++)for(let x=0;x<9;x++){
  const expected = x===2&&y===7 ? 'B' : ([[0,7],[1,7],[0,8],[1,8],[2,8]].some(p=>p[0]===x&&p[1]===y)?'.':full[y][x]);
  if(after[y][x]!==expected)throw new Error('Unexpected capture delta');
}
const f = n => Number(n.toFixed(2));
const svg = (body, extra='') => `<svg xmlns="http://www.w3.org/2000/svg" width="764" height="508" viewBox="0 0 764 508"><defs>
<radialGradient id="black" cx=".28" cy=".18" r=".9"><stop offset="0" stop-color="#685141"/><stop offset=".24" stop-color="#38302f"/><stop offset=".66" stop-color="#211a1e"/><stop offset="1" stop-color="#110e12"/></radialGradient>
<radialGradient id="white" cx=".25" cy=".16" r=".92"><stop offset="0" stop-color="#fffbe3"/><stop offset=".48" stop-color="#f3e6cc"/><stop offset=".78" stop-color="#ddc8a4"/><stop offset="1" stop-color="#b99973"/></radialGradient>
<linearGradient id="rice" x1="0" y1="0" x2="1" y2="1"><stop stop-color="#fff0c9"/><stop offset=".45" stop-color="#e7d6ab"/><stop offset="1" stop-color="#b79c70"/></linearGradient>
<radialGradient id="bean" cx=".25" cy=".2" r=".86"><stop stop-color="#836047"/><stop offset=".42" stop-color="#392b22"/><stop offset="1" stop-color="#171217"/></radialGradient>
${extra}</defs>${body}</svg>`;
function line(a,b,style){return `<path d="M${f(a[0])} ${f(a[1])} L${f(b[0])} ${f(b[1])}" ${style}/>`;}
const ell=(x,y,rx,ry,attrs)=>`<ellipse cx="${f(x)}" cy="${f(y)}" rx="${f(rx)}" ry="${f(ry)}" ${attrs}/>`;
function grid(n,xy,style){
 let out='';
 for(let c=0;c<n;c++)out+=line(xy(c,0),xy(c,n-1),style);
 for(let r=0;r<n;r++)out+=line(xy(0,r),xy(n-1,r),style);
 return out;
}
function marker(x,y,rx,ry,stone,look){
 if(look==='paper'){
  return ell(x,y,rx,ry, `fill="${stone==='B'?'#392e26':'#f1e5cc'}" stroke="#594334" stroke-width="1.2"`);
 }
 if(look==='food'){
   const angle=((Math.round(x*13+y*7)%37)-18)*2;
   if(stone==='W'){
     return `<g transform="translate(${f(x)} ${f(y)}) rotate(${angle})">${ell(2,3,rx*.76,ry*.35,'fill="#715133" opacity=".25"')}<path d="M ${f(-rx*.8)} 0 C ${f(-rx*.65)} ${f(-ry*.48)} ${f(rx*.55)} ${f(-ry*.52)} ${f(rx*.8)} 0 C ${f(rx*.52)} ${f(ry*.46)} ${f(-rx*.55)} ${f(ry*.48)} ${f(-rx*.8)} 0Z" fill="url(#rice)" stroke="#aa8b57" stroke-width=".7"/><path d="M${f(-rx*.52)} ${f(-ry*.12)} Q0 ${f(-ry*.34)} ${f(rx*.42)} ${f(-ry*.1)}" fill="none" stroke="#fff4d9" stroke-width=".9" opacity=".62"/></g>`;
   }
   return `<g transform="translate(${f(x)} ${f(y)}) rotate(${angle})">${ell(2,3,rx*.8,ry*.48,'fill="#694526" opacity=".33"')}<path d="M${f(-rx*.75)} 0 C${f(-rx*.8)} ${f(-ry*.7)} ${f(rx*.46)} ${f(-ry*.7)} ${f(rx*.76)} ${f(-ry*.16)} C${f(rx*.88)} ${f(ry*.43)} ${f(rx*.1)} ${f(ry*.7)} ${f(-rx*.2)} ${f(ry*.34)} C${f(-rx*.45)} ${f(ry*.15)} ${f(-rx*.72)} ${f(ry*.64)} ${f(-rx*.75)} 0Z" fill="url(#bean)" stroke="#291d1b" stroke-width=".8"/><path d="M${f(-rx*.4)} ${f(-ry*.21)} Q${f(-rx*.1)} ${f(-ry*.36)} ${f(rx*.17)} ${f(-ry*.27)}" stroke="#99724c" fill="none" stroke-width="1.1" opacity=".48"/></g>`;
 }
 const shadow=ell(x+2.9,y+3.0,rx*1.04,ry*1.02,'fill="#6d3924" opacity=".40"')+ell(x+1.6,y+2.1,rx,ry,'fill="#482b1d" opacity=".26"');
 const rim=ell(x,y,rx,ry,`fill="url(#${stone==='B'?'black':'white'})" stroke="${stone==='B'?'#140f13':'#a78358'}" stroke-width="${stone==='B'?'1.55':'1.3'}"`);
 const highlight=ell(x-rx*.27,y-ry*.37,rx*.27,ry*.105,`fill="${stone==='B'?'#d6b58c':'#fffbdc'}" opacity="${stone==='B'?'.28':'.64'}" transform="rotate(-8 ${f(x)} ${f(y)})"`);
 return shadow+rim+highlight;
}
function stones(rows,xy,rx,ry,look){
 let out='';
 for(let r=0;r<9;r++)for(let c=0;c<9;c++)if(/[BW]/.test(rows[r][c])){
  const [x,y]=xy(c,r);const a=typeof rx==='function'?rx(r):rx,b=typeof ry==='function'?ry(r):ry;
  out+=marker(x,y,a,b,rows[r][c],look);
 }
 return out;
}
function save(name,body,extra=''){fs.writeFileSync(new URL(name+'.svg',here),svg(body,extra));}
// Cropped view of a grid, showing the same lower-left nine-line SGF position.
// Board grid extends off-screen on top and right; the bowl and hand occlude lines.
const cornerXY=(c,r)=>[76+60*c+(8-r)*2.65,414-(8-r)*59];
const clip='<clipPath id="boardClip"><path d="M49 0 H762 V104 L685 157 L630 198 L569 206 L523 224 L483 248 L454 290 L447 340 L450 389 L470 429 L497 453 L28 453 Z"/></clipPath>';
let cropGrid='';
for(let c=0;c<19;c++)cropGrid+=line(cornerXY(c,-10),cornerXY(c,8),'stroke="#7c441e" stroke-width="1.4" opacity=".93"');
for(let r=-10;r<=8;r++)cropGrid+=line(cornerXY(0,r),cornerXY(18,r),'stroke="#7c441e" stroke-width="1.4" opacity=".93"');
save('corner-five',`<g clip-path="url(#boardClip)">${cropGrid}${stones(full,cornerXY,26.5,25.2,'stone')}</g>`,clip);
// Full 9x9 grid on the blank newspaper; perspective follows the paper.
// SGF y=0 is top, so its two unused upper rows are shown.
const riceXY=(c,r)=>[112+40.6*c-2.1*r,165+34.0*r];
save('rice-board',grid(9,riceXY,'stroke="#74533a" stroke-width="1.22" opacity=".82"')+stones(after,riceXY,12.4,10.2,'food'));
// A full 9x9 teaching grid shows all of the same position, without inventing moves.
const wallXY=(c,r)=>[150+44*c,32+44*r];
let wall=grid(9,wallXY,'stroke="#714725" stroke-width="1.4" opacity=".88"');
for(const [c,r] of [[2,2],[6,2],[4,4],[2,6],[6,6]]){const [x,y]=wallXY(c,r);wall+=ell(x,y,2.4,2.4,'fill="#73401f"');}
save('rice-question',wall+stones(after,wallXY,20.5,20.5,'stone'));
// Four pencil numbers on printed diagram, using author's "six" problem.
// Fourth move is not terminal: black can finish with bb as verified in solver.
const pp=(c,r)=>[280+29.1*c,54+29.1*r];
let textGrid=grid(9,pp,'stroke="#8a6f52" stroke-width="1.2" opacity=".8"')+stones(six,pp,11.9,11.9,'paper');
for(const [c,r,n] of variation){const [x,y]=pp(c,r);textGrid+=ell(x,y,8.4,8.4,'fill="#eddbb9" opacity=".92"')+`<text x="${f(x)}" y="${f(y+5.2)}" font-size="15.5" font-family="DejaVu Sans" font-style="italic" fill="#4e453a" text-anchor="middle">${n}</text>`;}
save('pencil-numbers',textGrid);
fs.writeFileSync(new URL('position-data.json',here),JSON.stringify({source:"claude/project-thread-vt3607 f6fa0d3c05d1be58edb4116b102c6098e4a5cfc1: docs/story/novel/sgf/scene_001_corner.sgf, art/to-draw-corner.png, art/to-draw-question.png, problems/problems.json",coordinateConvention:"top-down SGF; x/y zero-based; rows each contain nine intersections",cornerFive:full,riceQuestion:after,riceBoard:after,counts:{cornerFive:count(full),riceQuestion:count(after)},pencilNumbers:{sourceProblem:"six",initial:six,variation:variation.map(([x,y,n])=>({x,y,n,color:n%2?'B':'W'})),nextBlack:{x:1,y:1},notes:"Four legal moves from correct black first move cb, then aa, ba, ab; bb is a verified next move. White-first cb leaves no winning black reply in author's bounded solver. This is a chosen illustration variation, not specified in scene 385."}},null,2)+'\n');
