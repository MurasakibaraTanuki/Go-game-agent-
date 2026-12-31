/* Writes what the reference reader does, for NovelTest: node novel_walks.js Seventh_Board_Novel.html walks.txt play.txt
   Every line of a walk holds a scene, the hash of everything that the reader shows there, and the open choices. */
const fs = require('fs'), vm = require('vm');
const [html, out, playOut] = process.argv.slice(2);
const src = fs.readFileSync(html, 'utf8').match(/<script>([\s\S]*?)<\/script>/)[1];
class El {
  constructor(tag) { this.tag = tag; this.children = []; this.textContent = ''; }
  append(...v) { this.children.push(...v); }
  replaceChildren(...v) { this.children = v; }
  setAttribute() {}
}
const els = {}, store = {};
const context = { console, Math, JSON, Set, window: { scrollTo() {} }, confirm: () => true,
  document: { createElement: t => new El(t), getElementById: id => els[id] ?? (els[id] = new El(id)) },
  localStorage: { getItem: k => store[k], setItem: (k, v) => { store[k] = v; } } };
vm.createContext(context);
vm.runInContext(src, context);
const run = code => vm.runInContext(code, context), all = run('Object.keys(book.scenes)');
let z = 20261231;
const pick = n => { z = (Math.imul(z, 1664525) + 1013904223) >>> 0; return Math.floor(z / 4294967296 * n); };
const names = ['', 'Саша', 'Ким', ''], ranks = ['', '15k', '9k', '3k', '2k', '1d', '6d'], styles = ['none', 'fight', 'build', 'look'];
const count = Object.fromEntries(all.map(id => [id, 0])), lines = [];
let walks = 0;
while (walks < 45 || all.some(id => !count[id]) && walks < 400) {
  const seed = z | 0, card = { name: names[pick(4)], rank: ranks[pick(7)], style: styles[pick(4)], bird: '' };
  const fresh = all.filter(id => !count[id]).length, walk = [];
  run(`seed=${seed};card=${JSON.stringify(card)}`);
  const h = ['001'];
  for (;;) {
    run(`history=${JSON.stringify(h)};render()`);
    const prose = els.story.children.filter(e => e.tag === 'p' && ['', 'said', undefined].includes(e.className) || e.tag === 'div')
      .map(e => (e.tag === 'div' ? '# ' : '') + e.textContent.trim()).filter(Boolean);
    const cup = run('(()=>{const c=cupState(new Set(history));return [c.max,c.points,c.invited,c.seats].join()})()');
    const options = run('currentChoices(book.scenes[here()])').map(o => o.to), id = h.at(-1);
    walk.push(`${id} ${run('mark')(prose.join('\n') + '\n' + cup)} ${options.join()}`.trim());
    count[id]++;
    if (!options.length) break;
    const least = Math.min(...options.map(o => count[o])), best = options.filter(o => count[o] === least);
    h.push(pick(5) ? best[pick(best.length)] : options[pick(options.length)]);
  }
  walks++;
  if (walks <= 45 || all.filter(id => !count[id]).length < fresh)
    lines.push(`W ${seed} ${card.rank || '-'} ${card.style} ${card.name}`.trim(), ...walk);
}
const missing = all.filter(id => !count[id]);
if (missing.length) throw new Error('Not visited: ' + missing);
fs.writeFileSync(out, lines.join('\n') + '\n');
console.log(`${lines.filter(l => l[0] === 'W').length} walks of ${walks}, ${lines.length} lines, ${all.length} scenes`);

/* Whole stories one after another with one memory: short versions, skipping, training, the fair and problems.
   A line is an action and the hash of what it shows. */
const log = [], J = JSON.stringify, now = () => run('history.at(-1)');
const hash = text => context.mark(text);
const page = () => {
  run('view=null;render()');
  const prose = els.story.children.filter(e => e.tag === 'p' && ['', 'said', 'eyes', undefined].includes(e.className) || e.tag === 'div' && String(e.className).startsWith('voice'))
    .map(e => (e.tag === 'div' ? '# ' : e.className === 'eyes' ? '~ ' : '') + e.textContent.trim()).filter(Boolean);
  const free = run(`(()=>{const id=here(),e=eveningOf(id);if(fair.companions[id])return ['fair',tokens()].join();if(!e)return '';
    const o=opponentsFor(e.week);return [e.week,...[...o.members,...o.guests].map(p=>p.id+'/'+nameOf(p,e.week)+'/'+rankOf(p,e.week)),...tally('',true)].join()})()`);
  const season = run('seasonEnds(here())') ? els.story.children.filter(e => e.className === 'scores').flatMap(b => b.children.filter(t => t.tag === 'table')
    .flatMap(t => t.children.slice(1).map(r => r.children.map(c => c.textContent).join()))).sort().join(';') : '';
  log.push(`= ${now()} ${hash(prose.join('\n') + '\n' + free + '\n' + season)} ${run('canSkipFar()') ? 1 : 0}`);
};
const problems = run('book.problems'), prizes = run('fair.gifts');
run('card=emptyCard();memory={old:new Set(),now:new Set()};history=["001"]');
const trail = [];
for (let story = 0; story < 16; story++) {
  run('restart()');
  const seed = z | 0;
  run(`seed=${seed}`);
  log.push(`S ${seed}`);
  for (;;) {
    page();
    const id = now(), at = run('fair.companions[here()]?0:(eveningOf(here())||{}).week??-1');
    if (at >= 0) for (let n = pick(!at ? 30 : at === 13 ? 9 : 5); n > 0; n--) {
      const kind = pick(5), fairHere = at === 0;
      if (kind < 3) {
        const people = run(fairHere ? 'fair.people' : `(()=>{const o=opponentsFor(${at});return [...o.members,...o.guests]})()`);
        const p = people[pick(people.length)], outs = p.kind === 'member' ? ['win+', 'win', 'loss', 'loss+', 'resign', 'stop'] : ['win', 'loss', 'stop'];
        const o = outs[pick(outs.length)];
        run(`startGame(${J(p.id)},${at})`);
        const before = run('view.text');
        run(`endGame(${J(o)})`);
        log.push(`g ${p.id} ${at} ${o} ${hash([before, run('view.text'), run('view.talk'), run(`tally(${J(p.id)},${at === 13})`).join(), run('tokens()')].join('|'))}`);
      } else if (kind === 3 || !fairHere) {
        const pool = problems.filter(p => p.place === (fairHere ? 'fair' : 'club')), t = pool[pick(pool.length)];
        run(`openTask(${J(t.id)},${fairHere})`);
        for (let tries = 0, k = 0; k < 6; k++) {
          const p = pick(3) ? pick(81) : t.answer;
          run('view={...view,state:"open",last:undefined,note:"",text:"",board:""}');
          run(`tryPoint(${p})`);
          const v = run('view');
          log.push(`t ${t.id} ${p} ${tries} ${hash([v.state === 'solved' ? t.solved : v.note, v.text, v.state === 'open' ? '' : v.board].join('|'))}`);
          tries = v.tries;
          if (v.state === 'solved') break;
        }
      } else {
        const can = prizes.filter(g => run('tokens()') >= g.cost && !run('play.gifts').some(x => x.id === g.id));
        if (!can.length) continue;
        const g = can[pick(can.length)];
        run(`give(${J(g.id)})`);
        log.push(`p ${g.id} ${hash(run(`fair.companions[here()].gifts[${J(g.id)}]`) + run('tokens()'))}`);
      }
    }
    if (at >= 0) page();
    if (run('shortOf(book.scenes[here()])') && !pick(6)) { run('full=true'); log.push('f'); page(); }
    if (run('history.length>1') && !pick(25)) { run('view=null'); els.back.onclick(); log.push('b'); continue; }
    /* After the whole version the reference skips unread stories of others too, the app stops at them. */
    if (!run('full') && run('canSkipFar()') && pick(4)) { run('skipRead()'); log.push(`k ${hash(run('skipped').join(', '))}`); continue; }
    const options = run('currentChoices(book.scenes[here()])').map(o => o.to);
    if (!options.length) break;
    /* Every second story follows the one before it, otherwise there would be little to skip. */
    const to = story % 2 && options.includes(trail[story - 1][id]) && pick(12) ? trail[story - 1][id] : options[pick(options.length)];
    (trail[story] ??= {})[id] = to;
    run(`go(${J(to)})`);
    log.push(`> ${to}`);
  }
}
fs.writeFileSync(playOut, log.join('\n') + '\n');
const kinds = {};
for (const l of log) kinds[l[0]] = (kinds[l[0]] || 0) + 1;
console.log(log.length, 'actions', kinds);
