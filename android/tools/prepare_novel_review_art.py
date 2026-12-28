#!/usr/bin/env python3
"""Reproduce the reviewed 2×2 background sheets as independent Android assets."""
import hashlib
import json
import subprocess
from pathlib import Path

ANDROID = Path(__file__).resolve().parents[1]
ROOT = ANDROID / 'assets/novel'
SOURCE = ANDROID / 'novel-review/source'
# row-major order, background id, place, season, board state
SHEETS = {
    'office_travel': [
        ('office_old', 'office', 'winter', 'none'),
        ('office_new', 'office', 'winter', 'none'),
        ('station_winter', 'station', 'winter', 'none'),
        ('train_winter', 'train', 'winter', 'none'),
    ],
    'school_entry': [
        ('corridor', 'school corridor', 'winter', 'none'),
        ('entry_winter', 'school entrance', 'winter', 'none'),
        ('street_winter', 'street', 'winter', 'none'),
        ('cafe_winter_day', 'cafe', 'winter', 'empty'),
    ],
    'school_variants': [
        ('school_empty_autumn', 'school', 'autumn', 'empty'),
        ('school_empty_winter', 'school', 'winter', 'empty'),
        ('cafe_winter', 'cafe', 'winter', 'active'),
        ('school_winter', 'school', 'winter', 'active'),
    ],
    'autumn_more': [
        ('school_autumn', 'school', 'autumn', 'active'),
        ('cafe_empty_autumn', 'cafe', 'autumn', 'empty'),
        ('street_autumn', 'street', 'autumn', 'none'),
        ('cafe_empty_winter', 'cafe', 'winter', 'empty'),
    ],
    'hall_review': [
        ('hall_cleared', 'tournament hall', 'autumn', 'empty'),
        ('school_closing', 'school', 'winter', 'empty'),
        ('hall_pair_autumn', 'tournament hall', 'autumn', 'active'),
        ('hall_pair_winter', 'tournament hall', 'winter', 'active'),
    ],
    'review_details': [
        ('corridor_autumn', 'school corridor', 'autumn', 'none'),
        ('fair_market_day', 'covered market', 'winter', 'active'),
        ('school_review', 'school', 'autumn', 'empty'),
        ('hall_pair_empty', 'tournament hall', 'winter', 'empty'),
    ],
    'night_details': [
        ('hall_pair_empty_night', 'tournament hall', 'winter', 'empty'),
        ('station_winter_night', 'station', 'winter', 'none'),
        ('school_review_empty', 'school', 'autumn', 'empty'),
        ('school_closing_autumn', 'school', 'autumn', 'empty'),
    ],
}

def main():
    manifest = json.loads((ROOT / 'manifest.json').read_text())
    for sheet, panels in SHEETS.items():
        src = SOURCE / (sheet + '.webp')
        # Whole sheets are lossless sources, not packaged in the APK.
        if not src.is_file():
            raise FileNotFoundError(src)
        w, h = map(int, subprocess.check_output(
            ['magick', 'identify', '-format', '%w %h', str(src)], text=True).split())
        digest = hashlib.sha256(src.read_bytes()).hexdigest()
        for n, (name, location, season, state) in enumerate(panels):
            x, y = n % 2, n // 2
            left, right = w*x//2+2, w*(x+1)//2-2
            top, bottom = h*y//2+2, h*(y+1)//2-2
            file = f'backgrounds/{name}.webp'
            subprocess.run(['magick', str(src), '-crop',
                f'{right-left}x{bottom-top}+{left}+{top}', '+repage',
                '-strip', '-quality', '94', '-define', 'webp:method=6', str(ROOT/file)], check=True)
            manifest['backgrounds'][name] = {
                'file': file,
                'source': str(src.relative_to(ANDROID)),
                'sourceSha256': digest,
                'panel': [x, y, 2, 2],
                'location': location,
                'season': season,
                'boardState': state,
            }
    (ROOT/'manifest.json').write_text(json.dumps(manifest, ensure_ascii=False, indent=2)+'\n')
    print(f"Prepared {sum(len(p) for p in SHEETS.values())} reviewed background panels; {len(manifest['backgrounds'])} total.")

if __name__ == '__main__':
    main()
