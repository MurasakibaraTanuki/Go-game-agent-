// node check.cjs /path/to/docs/story/novel
const fs = require('node:fs')
const path = require('node:path')
const assert = require('node:assert/strict')
const read = file => JSON.parse(fs.readFileSync(file,'utf8'))
const dir = process.argv[2]
const book = read(path.join(dir,'dist/Seventh_Board_Novel.json'))
const games = read(path.join(dir,'story_games.json'))
const plan = read(path.join(__dirname,'placement.json'))
assert.equal(book.version,'2.24')
assert.equal(Object.keys(book.scenes).length,510)
assert.equal(Object.keys(games).length,15)
assert.equal(plan.text,'d9a6d547')
for (const [id,g] of Object.entries(games)) {
  const next = book.scenes[id].choices.map(c=>c.to)
  for (const to of [...g.win,...g.loss]) assert(book.scenes[to] && next.includes(to),id+' -> '+to)
}
const paths = new Set()
let count=0
assert.equal(Object.keys(plan.scenes).length,510)
for (let i=1;i<=510;i++) {
  const id=String(i).padStart(3,'0')
  const scene=book.scenes[id], frames=plan.scenes[id]
  const paragraphs=scene.text.split(/\n\s*\n/)
  assert.equal(frames[0].at,1)
  assert(!frames[0].if)
  let prev=0
  for (const f of frames) {
    if (f.bg === "novel-art/2.24/bg/corridor.png") assert.equal(i,483)
    if (i === 483) assert.equal(f.bg,"novel-art/2.24/bg/corridor.png")
    count++
    assert(Number.isInteger(f.at) && f.at>=prev && (f.at>prev || f.if))
    prev=f.at
    assert(f.starts && paragraphs[f.at-1]?.startsWith(f.starts),i+' / '+f.at)
    if(f.if) assert(scene.historyInserts.some(h=>JSON.stringify(h.requires)===JSON.stringify(f.if.requires)))
    for(const p of [f.bg,...f.people,...f.props]) {
      assert(p.startsWith('novel-art/') && !p.includes('..'))
      paths.add(p)
      if (p.endsWith('/certificate.png')) assert(i===510 && f.at>=3)
      if (p.endsWith('/sakaki-v2.png')) assert(i===496 || i===497 || i===498 && f.at<3)
      if (p.endsWith('/sota-red-v2.png')) assert(i===488 && f.at>=16 || i===490 || i===491 && f.at<21)
    }
  }
}
for(const p of paths) assert(fs.existsSync(path.resolve(__dirname,'../..',p)),p)
const frame=(i,n,seen=[])=>plan.scenes[String(i).padStart(3,"0")].filter(f=>f.at<=n && (!f.if || (f.if.requires||[]).every(r=>seen.includes(r)) && !(f.if.forbids||[]).some(r=>seen.includes(r)))).at(-1)
for(const [id,item] of Object.entries({504:'blanket',505:'warmer',508:'heater',509:'kettle'}))
  assert(frame(492,1,[id]).props[0].endsWith('/'+item+'.png'))
assert(!frame(492,1).props.length)
assert(frame(498,3).people[0].endsWith('/sakaki.png'))
assert(frame(500,1).bg.endsWith('/train.png'))
assert(frame(501,1).bg.endsWith('/platform.png'))
assert(frame(502,6).bg.endsWith('/hall-steps-v2.png'))
assert(frame(502,7).bg.endsWith('/wardrobe.png'))
assert(frame(502,26).starts==='[тут]')
for(const id of ['500','501']) assert.equal(book.scenes['502'].historyInserts.filter(x=>x.position==='here' && x.requires.includes(id)).length,1)
assert(![...paths].some(p=>p.endsWith('/app/mio.png')))
for(const [i,n] of [[488,13],[491,21],[491,23]])assert(frame(i,n).people[0].endsWith('/sota-shirt.png'))
for(let n=9;n<12;n++) assert(frame(504,n).bg.endsWith('/hall-steps-v2.png'))
assert(frame(492,1).bg.endsWith('/class-evening-v2.png'))
assert(frame(493,6).bg.endsWith('/class-morning-v2.png'))
assert(frame(506,1).bg.endsWith('/buffet-v2.png'))
assert(frame(291,3,['164','203']).bg.endsWith('/school_closed_inside_corrected.webp'))
assert(frame(291,3,['164']).bg.endsWith('/school_closed_door.webp'))
assert(frame(291,3,['165']).bg.endsWith('/291-cafe-v4.png'))
assert(frame(307,11,['300']).props.at(-1).endsWith('/307-later-v2.png'))
assert(frame(307,11,['301']).props.at(-1).endsWith('/299-intro-v2.png'))
assert(!frame(340,3).people.length)
assert(!frame(342,2).people.length)
assert(!frame(442,25).people.length)
assert(frame(268,3).bg.endsWith('/268-letter.webp'))
assert(frame(293,9).bg.endsWith('/293-return.webp'))
const cut = read(path.join(__dirname,'inserts.json')).scenes['175'][0]
assert(book.scenes['175'].historyInserts.some(h=>h.position===cut.position && h.text.startsWith(cut.starts) && JSON.stringify(h.forbids)===JSON.stringify(cut.if.forbids)))
assert(fs.existsSync(path.resolve(__dirname,'../..',cut.bg)))
// Background changes approved for review 2, including boundaries inside narration.
const cues = {
  "110": {
    "10": "novel-art/round11/plates/school_winter_corrected.webp"
  },
  "113": {
    "1": "novel-art/2.24/legacy/cafe_autumn.webp",
    "10": "novel-art/2.24/legacy/school_autumn.webp"
  },
  "116": {
    "1": "novel-art/2.24/legacy/school_autumn.webp",
    "3": "novel-art/2.24/legacy/cafe_autumn.webp",
    "5": "novel-art/2.24/legacy/school_autumn.webp"
  },
  "132": {
    "4": "novel-art/2.24/legacy/school_autumn.webp"
  },
  "146": {
    "1": "novel-art/2.24/legacy/corridor_autumn.webp",
    "9": "novel-art/2.24/legacy/school_autumn.webp"
  },
  "176": {
    "1": "novel-art/2.24/legacy/hall_empty_autumn.webp"
  },
  "238": {
    "1": "novel-art/2.24/legacy/school_autumn.webp"
  },
  "239": {
    "1": "novel-art/2.24/legacy/school_autumn.webp"
  },
  "240": {
    "1": "novel-art/2.24/legacy/school_autumn.webp"
  },
  "245": {
    "8": "novel-art/2.24/legacy/corridor.webp"
  },
  "258": {
    "1": "novel-art/2.24/legacy/cafe_autumn.webp"
  },
  "259": {
    "1": "novel-art/2.24/legacy/cafe_autumn.webp"
  },
  "290": {
    "4": "novel-art/2.23/bg/apartment.png"
  },
  "314": {
    "1": "novel-art/2.24/bg/storage-dark.webp"
  },
  "317": {
    "1": "novel-art/2.24/bg/storage-dark.webp",
    "17": "novel-art/2.24/legacy/school_autumn.webp"
  },
  "349": {
    "5": "novel-art/2.24/bg/hero-kitchen.webp"
  },
  "355": {
    "14": "novel-art/2.24/bg/yuki-mother-kitchen.webp"
  },
  "356": {
    "1": "novel-art/2.24/bg/yuki-mother-kitchen.webp"
  },
  "357": {
    "1": "novel-art/2.24/bg/yuki-mother-kitchen.webp"
  },
  "364": {
    "1": "novel-art/round11/plates/school_winter_corrected.webp"
  },
  "365": {
    "1": "novel-art/2.24/legacy/corridor.webp",
    "7": "novel-art/round11/plates/school_winter_corrected.webp"
  },
  "366": {
    "1": "novel-art/round11/plates/school_winter_corrected.webp"
  },
  "367": {
    "1": "novel-art/round11/plates/school_winter_corrected.webp"
  },
  "369": {
    "1": "novel-art/2.24/legacy/corridor.webp",
    "11": "novel-art/round11/plates/school_winter_corrected.webp"
  },
  "370": {
    "1": "novel-art/round11/plates/school_winter_corrected.webp"
  },
  "371": {
    "1": "novel-art/round11/plates/school_winter_corrected.webp"
  },
  "373": {
    "1": "novel-art/2.24/legacy/corridor.webp",
    "14": "novel-art/round11/plates/school_winter_corrected.webp"
  },
  "374": {
    "1": "novel-art/round11/plates/school_winter_corrected.webp"
  },
  "375": {
    "1": "novel-art/round11/plates/school_winter_corrected.webp"
  },
  "398": {
    "1": "novel-art/2.24/bg/market-dawn.webp"
  },
  "400": {
    "1": "novel-art/2.24/legacy/school_closing_autumn.webp"
  },
  "413": {
    "1": "novel-art/2.24/bg/hospital-december-am.webp"
  },
  "422": {
    "8": "novel-art/2.23/bg/ito-shop-v2.png"
  },
  "424": {
    "1": "novel-art/2.24/legacy/cafe_autumn.webp"
  },
  "425": {
    "1": "novel-art/2.24/legacy/cafe_autumn.webp"
  },
  "426": {
    "1": "novel-art/2.23/bg/office-v2.png",
    "7": "novel-art/2.24/bg/bureau-entrance.webp"
  },
  "432": {
    "9": "novel-art/2.24/bg/aya-kitchen-autumn.webp"
  },
  "433": {
    "1": "novel-art/2.24/bg/aya-kitchen-autumn.webp"
  },
  "446": {
    "8": "novel-art/2.24/bg/market-autumn.webp",
    "11": "novel-art/2.24/bg/river-bench.webp"
  },
  "449": {
    "1": "novel-art/2.24/bg/gallery-go.webp"
  },
  "450": {
    "1": "novel-art/2.24/legacy/school_autumn.webp",
    "17": "novel-art/2.24/bg/concourse-evening.webp"
  },
  "455": {
    "1": "novel-art/2.24/bg/aya-kitchen-winter.webp"
  },
  "456": {
    "1": "novel-art/2.24/bg/aya-kitchen-winter.webp"
  },
  "458": {
    "1": "novel-art/2.24/bg/terminus.webp",
    "12": "novel-art/2.24/bg/night-road.webp",
    "22": "novel-art/2.24/bg/mail-van.webp"
  },
  "459": {
    "1": "novel-art/2.24/bg/bakery-night.webp"
  },
  "465": {
    "1": "novel-art/2.24/legacy/school_closing_autumn.webp"
  },
  "466": {
    "1": "novel-art/2.24/legacy/school_closing_autumn.webp"
  },
  "471": {
    "1": "novel-art/2.24/legacy/school_closing_autumn.webp"
  },
  "477": {
    "1": "novel-art/2.24/legacy/school_closing_autumn.webp"
  },
  "478": {
    "1": "novel-art/2.24/legacy/school_closing_autumn.webp"
  },
  "040": {
    "1": "novel-art/round11/plates/school_closing_corrected.webp"
  },
  "036": {
    "14": "novel-art/2.24/legacy/cafe_autumn.webp",
    "33": "novel-art/2.24/legacy/school_autumn.webp"
  },
  "038": {
    "17": "novel-art/2.24/legacy/cafe_autumn.webp"
  },
  "054": {
    "1": "novel-art/2.24/legacy/cafe_autumn.webp",
    "15": "novel-art/2.24/legacy/school_autumn.webp"
  },
  "085": {
    "12": "novel-art/2.24/legacy/cafe_autumn.webp"
  }
}
for(const [id,starts] of Object.entries(cues)){
  let expected
  const paragraphs=book.scenes[id].text.split(/\n\s*\n/)
  for(let at=1; at<=paragraphs.length; at++){
    expected=starts[at] || expected
    if(expected) assert.equal(frame(id,at).bg,expected,id+' / '+at)
  }
}
console.log(count+' frames, '+paths.size+' assets, 15 games')
