#!/usr/bin/env python3
"""Extract the nine original school portrait avatars for artwork review."""
import hashlib
import json
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SOURCE = ROOT / 'source' / 'school-avatars.png'
OUT = ROOT / 'avatars'
SIDE = 150  # Same dimensions as existing player avatar choices.
CHARACTERS = (
    ('rin', 'Рин', 'student'),
    ('nana', 'Нана', 'student'),
    ('mio', 'Мио', 'student'),
    ('aya', 'Ая', 'student'),
    ('yuki', 'Юки', 'student'),
    ('kei', 'Кэй', 'student'),
    ('sota', 'Сота', 'student'),
    ('jun', 'Дзюн', 'student'),
    ('mori', 'Мори', 'teacher'),
)
def run(*args):
    subprocess.run([str(v) for v in args], check=True)
def dimensions(path):
    return tuple(int(v) for v in subprocess.check_output(
        ['identify', '-format', '%w %h', str(path)], text=True).split())

w, h = dimensions(SOURCE)
assert w == h and w % 3 == 0, 'Expected a square 3x3 atlas with equal-size cells'
cell = w // 3
OUT.mkdir(exist_ok=True)
entries = []
for i, (cid, name, role) in enumerate(CHARACTERS):
    x, y = i % 3, i // 3
    dst = OUT / (cid + '.webp')
    # Extract the exact cell; downscale with a point filter to preserve pixel edges.
    run('convert', SOURCE, '-crop', f'{cell}x{cell}+{x*cell}+{y*cell}',
        '+repage', '-filter', 'Point', '-resize', f'{SIDE}x{SIDE}!',
        '-define', 'webp:lossless=true', dst)
    assert dimensions(dst) == (SIDE, SIDE)
    entries.append({
        'id': cid, 'name': name, 'role': role, 'file': f'avatars/{cid}.webp',
        'sourceCell': [x, y], 'size': [SIDE, SIDE],
        'sha256': hashlib.sha256(dst.read_bytes()).hexdigest(),
    })
run('montage', *[ROOT / a['file'] for a in entries], '-tile', '3x3',
    '-geometry', '+0+0', '-define', 'webp:lossless=true', ROOT / 'avatars-overview.webp')
assert dimensions(ROOT / 'avatars-overview.webp') == (450, 450)
assert len(set(e['sha256'] for e in entries)) == 9
catalog = {
    'status': 'art_candidate_not_integrated',
    'source': 'source/school-avatars.png',
    'sourceSHA256': hashlib.sha256(SOURCE.read_bytes()).hexdigest(),
    'sourceSize': [w,h],
    'layout': {'columns':3, 'rows':3, 'cellSize':[cell,cell]},
    'preview': 'avatars-overview.webp',
    'avatars': entries,
}
(ROOT / 'avatar-catalog.json').write_text(json.dumps(catalog, ensure_ascii=False, indent=2)+'\n', encoding='utf-8')
print(f'PASS: {len(entries)} unique {SIDE}×{SIDE} avatars, source {w}×{h}; 8 students + teacher; art only')
