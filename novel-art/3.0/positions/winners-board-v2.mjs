import fs from 'node:fs';
// The archival board is intentionally unreadable. One continuous inscription per year,
// last three use the exact same path, and the final row glows around the plaque's gleam.
const pat=[
'M0 7 q7 -10 11 -3 t11 2 l4 -8 m-14 7 q6 7 14 4 m8 -9 q4 -7 8 -2 l-5 7 q8 -5 15 -4 l-2 7 m7 -11 q7 13 15 4',
'M0 4 q9 -8 12 2 t12 0 m-3 -8 q-7 9 -2 12 m10 -9 l6 7 7 -10 5 8 m5 -8 q8 0 8 6 t10 2',
'M0 7 q12 -13 13 -2 t11 2 m5 -10 q-4 12 5 13 l6 -7 m7 -5 q4 9 10 5 l6 -9 8 8',
'M0 8 l7 -10 6 7 7 -4 q4 8 11 3 m7 -9 q10 3 9 8 l7 -8 m5 7 q6 -12 15 -4',
'M0 6 q9 -11 14 -3 l-1 6 9 -5 m4 -7 q4 13 10 10 q4 -9 10 -6 l6 9 7 -9',
'M0 4 q6 -9 12 -3 t6 7 l8 -9 m6 7 q6 -12 15 -3 l-4 7 m11 -10 l7 10 7 -7 9 2',
'M0 8 q5 -13 13 -7 l2 7 8 -7 m4 8 q11 3 11 -7 l6 8 m7 -10 q8 11 20 3',
'M0 8 l9 -11 8 10 5 -8 m8 4 q7 -7 11 -1 t13 6 m4 -10 l8 8 7 -8 7 5',
'M0 8 q4 -13 12 -7 l6 9 7 -10 m8 -1 q-5 13 7 11 l6 -7 m8 -5 q8 0 9 8 l10 -9 7 5'
];
const y=[45,74,104,134,163,191,219,246,274,302,330];
let body='';
for(let i=0;i<11;i++){
 const index=Math.min(i,8), d=pat[index];
 body+=`<g data-row="${i+1}" data-name-id="${index+1}" transform="translate(${i===10?339:339} ${y[i]}) scale(1.26 .9)" fill="none" stroke-linecap="round" stroke-linejoin="round"><path d="${d}" stroke="#211008" stroke-width="2.1" transform="translate(.2 1.4)"/><path d="${d}" stroke="${i===10?'#eabf6b':'#a97a42'}" stroke-width="${i===10?1.35:.9}"/>${i===10?`<path d="${d}" stroke="#ffdf91" stroke-width=".55" opacity=".8"/>`:''}</g>`;
}
fs.writeFileSync(new URL('winners-board-v2.svg',import.meta.url),`<svg xmlns="http://www.w3.org/2000/svg" width="764" height="508" viewBox="0 0 764 508">${body}</svg>`);
