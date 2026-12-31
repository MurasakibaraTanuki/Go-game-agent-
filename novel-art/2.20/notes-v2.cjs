/* Run with Node, sharp and fonts Caveat, Lora, DejaVu Sans installed.
   These are transparent game layers, independent of the painted backgrounds. */
const fs=require('fs'), sharp=require('sharp')
const moves=[...fs.readFileSync('game.sgf','utf8').matchAll(/;([BW])\[([a-i])([a-i])\]/g)]
if(moves.length!==18)throw Error('Check game excerpt')
const svg=(w,h,body)=>Buffer.from('<svg xmlns="http://www.w3.org/2000/svg" width="'+w+'" height="'+h+'">'+body+'</svg>')
function write(line,y,sz,angle=0,font="Caveat"){
 if(y===222||y===335)line=Array.from(line,(c,i)=>'<tspan dx="'+(c===" "?23:0)+'" dy="'+[0,7,-11,6,-5,8,-4,-6,9,-2,-6,7,-3][i%5]+'" rotate="'+[-5,7,-8,4,-2,7,-6,3,8,-4,5,-7,2][i%5]+'">'+(c===" "?"&#160;":c)+"</tspan>").join("")
 return '<text text-anchor="middle" x="380" y="'+y+'" transform="rotate('+angle+' 380 '+y+')" font-family="'+font+'" font-size="'+sz+'" fill="#423633">'+line+'</text>'
}
function note(id,n){
 let s=write('Будем знакомы'+(n===18?'':'.'),222,80,-2)
 if(n!==18)s+=write('Ваш ход',335,84,1)
 if(n===11)s+=write('Будем знакомы',1220,71,1)
 for(let i=0;i<9;i++){
  let x=136+i*61,y=503+i*61
  s+='<path d="M'+x+' 503v488 M136 '+y+'h488" stroke="#574337" stroke-width="3.2"/>'
 }
 for(let i of [2,6])for(let j of [2,6])s+='<circle cx="'+(136+i*61)+'" cy="'+(503+j*61)+'" r="6" fill="#483b36"/>'
 moves.slice(0,n).forEach(([,c,a,b],i)=>{
 const x=136+(a.charCodeAt()-97)*61,y=503+(b.charCodeAt()-97)*61
 s+='<g transform="translate('+x+' '+y+')"><circle r="25" stroke="#392f2c" stroke-width="4" fill="'+(c==='B'?'#423b39':'#fff3d9')+'"/>'
 if(i===(n===11?9:n-1))s+='<ellipse rx="34" ry="35" stroke="#493630" stroke-width="4" fill="none"/>'
 s+='</g>'
 })
 layer(id+"-v2",s)
}
function layer(id,s){sharp(svg(760,1448,s)).png().toFile('props/'+id+'.png')}
note('299-intro',10);note('300-reply',11);note('307-later',18)
