#!/usr/bin/env python3
"""Build exact demonstration-board graphics from Go intersections, not image-model stones."""
import json
import subprocess
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]/'assets/novel'
LETTERS='ABCDEFGHJKLMNOPQRST'

def coordinate(move):
    return LETTERS.index(move[0]), 19-int(move[1:])

def replay(moves):
    board={}
    history=set()
    def neighbors(p):
        x,y=p
        return [(a,b) for a,b in ((x-1,y),(x+1,y),(x,y-1),(x,y+1)) if 0<=a<19 and 0<=b<19]
    def group(p):
        color=board[p];members={p};stack=[p]
        while stack:
            for q in neighbors(stack.pop()):
                if board.get(q)==color and q not in members:
                    members.add(q);stack.append(q)
        return members,{q for p in members for q in neighbors(p) if q not in board}
    for i,move in enumerate(moves):
        point=coordinate(move);color='B' if i%2==0 else 'W'
        assert point not in board,(i,move)
        board[point]=color
        for q in neighbors(point):
            if q in board and board[q]!=color:
                members,liberties=group(q)
                if not liberties:
                    for x in members:del board[x]
        assert group(point)[1],(i,move)
        state=frozenset(board.items());assert state not in history
        history.add(state)
    return board

def positions():
    data=json.loads((ROOT/'teaching_positions.json').read_text())
    for key,p in data.items():
        assert p['size']==19
        coords={(s['x'],s['y']):s['color'] for s in p['stones']}
        assert len(coords)==len(p['stones']) and all(0<=x<19 and 0<=y<19 and c in ('B','W') for (x,y),c in coords.items()),key
        if 'moves' in p:
            assert replay(p['moves'])==coords and p['moves'][-1]==p['lastMove'],key
    famous=data['alphago_lee_sedol_game4_move78']
    assert len(famous['moves'])==78 and famous['moves'][-1]=='L11'
    assert sum(s['color']=='B' for s in famous['stones'])==39
    assert sum(s['color']=='W' for s in famous['stones'])==39
    return data

def draw_board(p,target):
    """Rasterize a new exact board surface for a scene layer using ImageMagick drawing primitives."""
    # Render at 2x to retain round stones when downscaled onto the wall board.
    side=760;start=38;step=38
    args=['magick','-size',f'{side}x{side}','gradient:#f6c169-#eeb050',
          '-fill','none','-stroke','#67411f','-strokewidth','2.3']
    for i in range(19):
        k=start+step*i;end=start+18*step
        args.extend(['-draw',f'line {start},{k} {end},{k} line {k},{start} {k},{end}'])
    for x in (3,9,15):
        for y in (3,9,15):
            a,b=start+step*x,start+step*y
            args.extend(['-fill','#67411f','-stroke','none','-draw',f'circle {a},{b} {a+4.2},{b}'])
    for stone in p['stones']:
        a,b=start+step*stone['x'],start+step*stone['y']
        args.extend(['-fill','#282321' if stone['color']=='B' else '#f7ead5',
                     '-stroke','#453328','-strokewidth','1.4','-draw',f'circle {a},{b} {a+16.6},{b}'])
    if p.get('lastMove'):
        x,y=coordinate(p['lastMove']);a,b=start+step*x,start+step*y
        args.extend(['-fill','none','-stroke','#b84738','-strokewidth','2.3','-draw',f'circle {a},{b} {a+5.6},{b}'])
    args.extend(['-depth','8',str(target)])
    subprocess.run(args,check=True)

if __name__=='__main__':
    print('OK: verified positions: '+', '.join(positions()))
