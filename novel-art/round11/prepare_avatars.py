#!/usr/bin/env python3
"""Extract the school portrait avatars from the original and revised sources."""
import hashlib
import json
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent
ORIGINAL = 'source/school-avatars.png'
REVISED = 'source/school-avatars-distinct.png'
RIN = 'source/rin-avatar-distinct.png'
OUT = ROOT / 'avatars'
SIDE = 150  # Same dimensions as existing player avatar choices.
CHARACTERS = (
    ('rin', 'Рин', 'student', RIN),
    ('nana', 'Нана', 'student', REVISED),
    ('mio', 'Мио', 'student', REVISED),
    ('aya', 'Ая', 'student', REVISED),
    ('yuki', 'Юки', 'student', REVISED),
    ('kei', 'Кэй', 'student', ORIGINAL),
    ('sota', 'Сота', 'student', ORIGINAL),
    ('jun', 'Дзюн', 'student', ORIGINAL),
    ('mori', 'Мори', 'teacher', ORIGINAL),
)
def run(*args):
    subprocess.run([str(v) for v in args], check=True)
def dimensions(path):
    return tuple(int(v) for v in subprocess.check_output(
        ['identify', '-format', '%w %h', str(path)], text=True).split())
def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

sources = {}
for name, columns in ((ORIGINAL, 3), (REVISED, 3), (RIN, 1)):
    w, h = dimensions(ROOT / name)
    assert w == h and w % columns == 0, f'Invalid source dimensions: {name}'
    cell = w // columns
    sources[name] = {
        'sha256': sha256(ROOT / name),
        'size': [w, h],
        'layout': {'columns': columns, 'rows': columns, 'cellSize': [cell, cell]},
    }

OUT.mkdir(exist_ok=True)
entries = []
for i, (cid, name, role, source) in enumerate(CHARACTERS):
    x, y = (0, 0) if source == RIN else (i % 3, i // 3)
    cell = sources[source]['layout']['cellSize'][0]
    dst = OUT / (cid + '.webp')
    # Extract the exact cell; downscale with a point filter to preserve pixel edges.
    run('convert', ROOT / source, '-crop', f'{cell}x{cell}+{x*cell}+{y*cell}',
        '+repage', '-filter', 'Point', '-resize', f'{SIDE}x{SIDE}!',
        '-define', 'webp:lossless=true', dst)
    assert dimensions(dst) == (SIDE, SIDE)
    entries.append({
        'id': cid, 'name': name, 'role': role, 'file': f'avatars/{cid}.webp',
        'source': source, 'sourceCell': [x, y], 'size': [SIDE, SIDE],
        'sha256': sha256(dst),
    })
run('montage', *[ROOT / a['file'] for a in entries], '-tile', '3x3',
    '-geometry', '+0+0', '-define', 'webp:lossless=true', ROOT / 'avatars-overview.webp')
assert dimensions(ROOT / 'avatars-overview.webp') == (450, 450)
assert len(set(e['sha256'] for e in entries)) == 9
catalog = {
    'status': 'art_candidate_not_integrated',
    'revision': 2,
    'sources': sources,
    'preview': 'avatars-overview.webp',
    'avatars': entries,
}
(ROOT / 'avatar-catalog.json').write_text(json.dumps(catalog, ensure_ascii=False, indent=2)+'\n', encoding='utf-8')
print(f'PASS: {len(entries)} unique {SIDE}×{SIDE} avatars; 8 students + teacher; art only')
