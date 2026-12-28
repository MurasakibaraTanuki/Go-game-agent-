#!/usr/bin/env python3
"""Reproduce the reviewed 2×2 background sheets as independent Android assets."""
import hashlib
import json
import subprocess
import tempfile
from novel_teaching_board import positions, draw_board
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
    'teaching_review': [
        ('school_yuki_lecture', 'school', 'autumn', 'empty'),
        ('school_review', 'school', 'autumn', 'empty'),
        ('school_review_empty', 'school', 'autumn', 'empty'),
        ('school_yuki_private', 'school', 'autumn', 'empty'),
    ],
}

# Local board face measured on cropped 883 x 439/440 panels. Mask out
# foreground heads/hands, keeping the generated figure in front of the board.
# This is a game-diagram layer, not AI-invented stone placement.
HEAD = 'polygon 177,216 180,211 187,206 194,203 202,201 211,204 218,207 218,216'
TEACHING = {
    'school_yuki_lecture': ('alphago_lee_sedol_game4_move78', 'yuki', [338,47,218,216], [HEAD]),
    'school_review': ('ko_capture', 'nana', [338,47,218,216], [HEAD]),
    'school_review_empty': ('ko_capture', None, [338,48,218,215], []),
    'school_yuki_private': ('local_review', 'yuki', [338,48,218,215], [
        'polygon 70,215 71,205 75,194 82,187 91,182 100,181 109,182 119,186 126,192 131,201 132,215',
        'polygon 218,116 211,118 207,121 205,125 207,129 213,131 218,133',
    ]),
}

def teaching_panel(src, crop, name, output):
    position, presenter, rect, masks = TEACHING[name]
    x, y, width, height = rect
    with tempfile.TemporaryDirectory() as tmp:
        tmp = Path(tmp)
        base, board, mask, overlay = (tmp / (p+'.png') for p in ('base','board','mask','overlay'))
        subprocess.run(['magick',str(src),'-crop',crop,'+repage',str(base)],check=True)
        draw_board(positions()[position],board)
        args=['magick','-size',f'{width}x{height}','xc:white','-fill','black','-stroke','none']
        for occlusion in masks:
            args.extend(['-draw',occlusion])
        subprocess.run(args+[str(mask)],check=True)
        subprocess.run(['magick',str(board),'-resize',f'{width}x{height}!',str(mask),
                        '-alpha','off','-compose','CopyOpacity','-composite',str(overlay)],check=True)
        subprocess.run(['magick',str(base),str(overlay),'-geometry',f'+{x}+{y}',
                        '-compose','over','-composite','-strip','-quality','94',
                        '-define','webp:method=6',str(output)],check=True)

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
            crop=f'{right-left}x{bottom-top}+{left}+{top}'
            if sheet == 'teaching_review':
                teaching_panel(src,crop,name,ROOT/file)
            else:
                subprocess.run(['magick', str(src), '-crop', crop, '+repage',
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
            if sheet == 'teaching_review':
                pos,presenter,rect,_ = TEACHING[name]
                manifest['backgrounds'][name].update({
                    'teachingBoard': {'position':pos, 'rect':rect, 'source':'teaching_positions.json'},
                    'presenter':presenter,
                })
    (ROOT/'manifest.json').write_text(json.dumps(manifest, ensure_ascii=False, indent=2)+'\n')
    print(f"Prepared {sum(len(p) for p in SHEETS.values())} reviewed background panels; {len(manifest['backgrounds'])} total.")
    if (SOURCE / "round10").is_dir():
        from prepare_novel_round10_art import main as round10
        round10()

if __name__ == '__main__':
    main()
