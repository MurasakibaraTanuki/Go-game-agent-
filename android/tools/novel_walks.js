/* Writes the walks of the reference reader that NovelTest repeats: node novel_walks.js Seventh_Board_Novel.html out.txt
   Every line of a walk holds a scene, the hash of everything that the reader shows there, and the open choices. */
const fs = require('fs'), vm = require('vm');
const [html, out] = process.argv.slice(2);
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
