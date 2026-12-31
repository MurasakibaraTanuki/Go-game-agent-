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
for (let i=481;i<=510;i++) {
  const scene=book.scenes[i], frames=plan.scenes[i]
  const paragraphs=scene.text.split(/\n\s*\n/)
  assert.equal(frames[0].at,1)
  assert(!frames[0].if)
  let prev=0
  for (const f of frames) {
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
const frame=(i,n,seen=[])=>plan.scenes[i].filter(f=>f.at<=n && (!f.if || f.if.requires.every(r=>seen.includes(r)))).at(-1)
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
console.log(count+' frames, '+paths.size+' assets, 15 games')
