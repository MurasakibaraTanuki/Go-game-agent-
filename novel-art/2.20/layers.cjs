/* Run with Node, sharp and fonts Caveat, Lora, DejaVu Sans installed.
   These are transparent game layers, independent of the painted backgrounds. */
const fs=require('fs'), sharp=require('sharp')
const moves=[...fs.readFileSync('game.sgf','utf8').matchAll(/;([BW])\[([a-i])([a-i])\]/g)]
if(moves.length!==18)throw Error('Check game excerpt')
const svg=(w,h,body)=>Buffer.from('<svg xmlns="http://www.w3.org/2000/svg" width="'+w+'" height="'+h+'">'+body+'</svg>')
function write(line,y,sz,angle=0,font="Caveat"){
 if(y===222||y===335)line=Array.from(line,(c,i)=>'<tspan dx="'+(c===" "?23:0)+'" dy="'+[0,3,-5,4,-2][i%5]+'" rotate="'+[1,-4,2,-2,3][i%5]+'">'+(c===" "?"&#160;":c)+"</tspan>").join("")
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
 layer(id,s)
}
function layer(id,s){sharp(svg(760,1448,s)).png().toFile('props/'+id+'.png')}
note('299-intro',10);note('300-reply',11);note('307-later',18)
layer('299-menu','<path d="M84 599H676M84 827H676" stroke="#754534" stroke-width="3"/>'+write('Среда.',687,65,0,'Lora')+write('Рис, рыба',780,68,0,'Lora'))
layer('306-yuki',write('Вернусь в шесть.',605,78,-3)+write('Сама назначила',863,76,-2))
for(const [hh,mm,id] of [[22,40,'2240'],[2,45,'0245'],[6,4,'0604']]){
 let c='<circle cx="55" cy="55" r="52" fill="#78859e" stroke="#101325" stroke-width="4"/>'
 for(let i=1;i<=12;i++){
 const a=i*Math.PI/6
 c+='<text x="'+(55+40*Math.sin(a))+'" y="'+(59-40*Math.cos(a))+'" font-size="12" font-weight="bold" text-anchor="middle" font-family="DejaVu Sans" fill="#11172a">'+i+'</text>'
 }
 for(const [angle,len,w]of [[hh*30+mm/2,23,5],[mm*6,32,3]]) c+='<path transform="rotate('+angle+' 55 55)" d="M55 55v-'+len+'" stroke="#090f1c" stroke-width="'+w+'" stroke-linecap="round"/>'
 sharp(svg(110,110,c+'<circle cx="55" cy="55" r="4" fill="#181628"/>')).png().toFile('props/clock-'+id+'.png')
}
