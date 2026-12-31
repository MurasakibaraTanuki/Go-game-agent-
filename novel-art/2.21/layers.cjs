const sharp=require('sharp')
const svg=(w,h,t)=>Buffer.from('<svg xmlns="http://www.w3.org/2000/svg" width="'+w+'" height="'+h+'">'+t+'</svg>')
async function render(){
 const ink=svg(1672,941,`<g fill="#273453" font-family="Caveat" transform="rotate(-4 1190 640)">
 <text x="866" y="638" font-size="77">Получено 14 сентября</text>
 <text x="1350" y="765" font-size="116" transform="skewX(-9) translate(110 0)">Ая</text>
 <path d="M1290 786 Q1590 732 1460 775 L1370 796" stroke="#273453" stroke-width="4" fill="none"/></g>`)
 await sharp(ink).png().toFile('268-ink.png')
 await sharp('letter.png').composite([{input:ink}]).webp({quality:95}).toFile('268-letter.webp')
 const label=svg(700,294,`<g fill="#5a3226" font-family="DejaVu Sans" text-anchor="middle"><text x="350" y="94" font-size="34" letter-spacing="4">ОБРАТНЫЙ БИЛЕТ</text><path d="M103 118H597" stroke="#915134" stroke-width="3" stroke-dasharray="6 5"/><text x="350" y="213" font-size="86" font-weight="bold">22:40</text></g>`)
 const ticket=await sharp('ticket.png').extract({left:105,top:100,width:1586,height:674}).resize(700,294,{fit:'fill'}).composite([{input:label}]).png().toBuffer()
 const layers=[]
 for(let i=0;i<7;i++){
   const input=await sharp(ticket).rotate(i===6?-11:6-i,{background:'#0000'}).png().toBuffer()
   const left=i===6?93:707+i*33,top=i===6?314:62+i*107
   const shadow=await sharp(input).ensureAlpha().linear([0,0,0,0.52],[10,6,12,0]).blur(5).png().toBuffer()
   layers.push({input:shadow,left:left+5,top:top+10},{input,left,top})
 }
 await sharp({create:{width:1672,height:941,channels:4,background:'#0000'}}).composite(layers).png().toFile('293-tickets.png')
 await sharp('../round11/cg/293-finale-01.webp').resize(1672,941).blur(17).modulate({brightness:0.59}).composite([{input:'293-tickets.png'}]).webp({quality:95}).toFile('293-return.webp')
}
render().catch(e=>{console.error(e);process.exitCode=1})
