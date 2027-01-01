import fs from 'node:fs';
import assert from 'node:assert/strict';
const read=n=>fs.readFileSync(new URL(n,import.meta.url),'utf8');
const d=JSON.parse(read('position-data.json'));
const before=d.cornerFive.map(r=>r.split(''));
const after=d.riceQuestion.map(r=>r.split(''));
const L='abcdefghi';
const authorSetup={B:['ag','bg','cg','dg','dh','di','ei','af','bf','cf'],W:['ae','be','ce','de','df','ef','eg','eh','fh','fi','ai','bi','ci','ah','bh']};
const fromSgf=Array.from({length:9},()=>Array(9).fill('.'));
for(const [color,coords] of Object.entries(authorSetup))for(const p of coords)fromSgf[L.indexOf(p[1])][L.indexOf(p[0])]=color;
assert.deepEqual(before,fromSgf);
const adjacent=(x,y)=>[[x+1,y],[x-1,y],[x,y+1],[x,y-1]].filter(([a,b])=>a>=0&&a<9&&b>=0&&b<9);
function chain(board,x,y){
 const color=board[y][x],group=new Map(),libs=new Set(),stack=[[x,y]];
 while(stack.length){const [a,b]=stack.pop(),k=a+','+b;if(group.has(k))continue;group.set(k,[a,b]);for(const [c,d] of adjacent(a,b)){if(board[d][c]==='.')libs.add(c+','+d);else if(board[d][c]===color)stack.push([c,d]);}}
 return {group,libs};
}
function move(board,x,y,color){
 const b=board.map(r=>[...r]);assert.equal(b[y][x],'.');b[y][x]=color;
 for(const [a,c] of adjacent(x,y)){if(b[c][a]!=='.'&&b[c][a]!==color){const g=chain(b,a,c);if(!g.libs.size)for(const [i,j] of g.group.values())b[j][i]='.';}}
 assert(chain(b,x,y).libs.size>0,'suicide');
 return b;
}
assert.deepEqual(move(before,2,7,'B'),after);
assert.deepEqual(d.riceBoard,d.riceQuestion);
let variation=d.pencilNumbers.initial.map(r=>r.split(''));
for(const {x,y,color} of d.pencilNumbers.variation)variation=move(variation,x,y,color);
move(variation,d.pencilNumbers.nextBlack.x,d.pencilNumbers.nextBlack.y,'B');
for(const n of ['tanabe-window-v2','tanabe-inside-v2','tanabe-inside-board-v2','four-notes'])assert.equal((read(n+'.svg').match(/<path /g)||[]).length,38,n);
const stones=read('stone-count.svg');
assert.equal((stones.match(/data-stone=/g)||[]).length,180);
assert.equal((stones.match(/id="group-/g)||[]).length,18);
assert.equal(JSON.parse(read('stone-count.json')).groups.every(x=>x.stones===10),true);
console.log('PASS: SGF setup, five-stone capture, four legal pencil moves + fifth, four exact 19x19 grids, 180 stones in 18 groups.');
