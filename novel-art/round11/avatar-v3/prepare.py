#!/usr/bin/env python3
"""Split the candidate character atlas, preserving hard pixel edges."""
import hashlib
import json
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SOURCE = ROOT / 'source.png'
SIDE = 150
CHARACTERS = [
    ('rin', 'Рин', 'student', 23),
    ('nana', 'Нана', 'student', 22),
    ('mio', 'Мио', 'student', 20),
    ('aya', 'Ая', 'student', 21),
    ('yuki', 'Юки', 'student', 22),
    ('kei', 'Кэй', 'student', 24),
    ('sota', 'Сота', 'student', 24),
    ('jun', 'Дзюн', 'student', 23),
    ('mori', 'Мори', 'teacher', None),
]

def run(*args):
    subprocess.run([str(x) for x in args], check=True)

def size(path):
    return tuple(map(int, subprocess.check_output(
        ['identify', '-format', '%w %h', str(path)], text=True).split()))

def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

w, h = size(SOURCE)
assert w == h and w % 3 == 0, (w, h)
cell = w // 3
out = ROOT / 'avatars'
out.mkdir(exist_ok=True)
entries = []
for i, (cid, title, role, age) in enumerate(CHARACTERS):
    x, y = i % 3, i // 3
    dst = out / f'{cid}.webp'
    run('convert', SOURCE, '-crop', f'{cell}x{cell}+{x*cell}+{y*cell}',
        '+repage', '-filter', 'Point', '-resize', f'{SIDE}x{SIDE}!',
        '-define', 'webp:lossless=true', dst)
    assert size(dst) == (SIDE, SIDE)
    entries.append({
        'id': cid, 'name': title, 'role': role, 'age': age,
        'cell': [x, y], 'file': f'avatars/{cid}.webp',
        'size': [SIDE, SIDE], 'sha256': sha(dst)
    })
assert len({a['sha256'] for a in entries}) == len(entries)
preview = ROOT / 'overview.webp'
run('montage', *[ROOT / a['file'] for a in entries], '-tile', '3x3',
    '-geometry', '+0+0', '-define', 'webp:lossless=true', preview)
assert size(preview) == (SIDE*3, SIDE*3)
manifest = {
    'revision': 3, 'status': 'art_candidate_not_integrated',
    'source': {'file': SOURCE.name, 'sha256': sha(SOURCE), 'size': [w, h],
        'layout': {'columns': 3, 'rows': 3, 'cellSize': [cell, cell]}},
    'references': {'conceptsCommit': '8d7eda3812c3b04c1a8dc480ff07312732ab0db5',
        'manuscriptCommit': 'fbbf0ee343ee33488c0aab73f59375fe55ea6a93',
        'previousAvatarsCommit': '8c93d9bf6bad91d758f026b4b59e7805c7f68607'},
    'preview': preview.name, 'avatars': entries
}
(ROOT / 'catalog.json').write_text(json.dumps(manifest, ensure_ascii=False, indent=2)+'\n', encoding='utf-8')
print(f'PASS: {len(entries)} distinct {SIDE}x{SIDE} images; {size(preview)} preview')
