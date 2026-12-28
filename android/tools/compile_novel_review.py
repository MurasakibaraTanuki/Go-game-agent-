#!/usr/bin/env python3
"""Compile hand-authored paragraph directions, preserving the original story export."""
import collections
import hashlib
import json
import re
from pathlib import Path

ANDROID = Path(__file__).resolve().parents[1]
ROOT = ANDROID / 'assets/novel'
DIRECTIONS = ANDROID / 'novel-review/stage.txt'
CHARACTERS = dict(zip('RNMAYKSJT', ('rin','nana','mio','aya','yuki','kei','sota','jun','mori')))
EMOTIONS = dict(zip('nfh asb'.replace(' ',''), ('neutral','focused','happy','annoyed','sad','bashful')))
WARDROBES = {'d':'default','a':'autumn','w':'winter','g':'default'}

def paragraphs(text):
    return re.split(r'\n\n+', text)

def story_versions(scene):
    versions = {'text':scene['text']}
    if scene.get('again'):
        versions['again'] = scene['again']
    for j, eye in enumerate(scene.get('eyes', [])):
        versions[f'eyes:{j}'] = eye['text']
    return versions

def conditional_versions(scene):
    for i, insert in enumerate(scene.get('historyInserts', [])):
        yield f'insert:{i}', insert['text'], insert['position']
    for i, reaction in enumerate(scene.get('sportReactions', [])):
        for result in ('invited', 'notInvited'):
            yield f'sport:{i}:{result}', reaction[result], 'after'

def main():
    manifest = json.loads((ROOT/'manifest.json').read_text())
    story = json.loads((ROOT/'story.json').read_text())
    previous = json.loads((ROOT/'cues.json').read_text())
    compiled = {i:{} for i in story['scenes']}
    expected = {(i,v):t for i,s in story['scenes'].items() for v,t in story_versions(s).items()}
    seen = set()
    counts = collections.Counter()

    def cast(actors, wardrobe):
        if actors == '-':
            return []
        result = []
        for token in actors.split():
            assert len(token) in (2,3), token
            name, head = CHARACTERS[token[0]], EMOTIONS[token[1]]
            change = token[2] if len(token)==3 else wardrobe
            ch = manifest['characters'][name]
            options = [(k,v) for k,v in ch['bodies'].items() if v['outfit']==WARDROBES[change]]
            if change=='g':
                # Some characters' second default pose is labeled presenting, not gesture.
                options = options[1:]
            assert options and head in ch['heads'], (token, options)
            result.append({'character':name,'head':head,'body':options[0][0]})
        assert len(result)<=3 and len({x['character'] for x in result})==len(result), actors
        return result

    def frame(bg, actors):
        assert bg in manifest['backgrounds'], bg
        return {'background':bg,'cast':actors}

    for line_no, raw in enumerate(DIRECTIONS.read_text().splitlines(),1):
        if not raw or raw.startswith('#'):
            continue
        try:
            ident, bg, wardrobe, initial, updates = raw.split('|')
            i, sep, version = ident.partition('@')
            version = version if sep else 'text'
            key = (i,version)
            assert key not in seen and key in expected, key
            seen.add(key)
            length = len(paragraphs(expected[key]))
            actors = cast(initial, wardrobe)
            changes = {}
            if updates:
                for operation in updates.split(';'):
                    idx, next_bg, next_cast = operation.split('/')
                    idx = int(idx)
                    assert 0 < idx < length and idx not in changes, (idx,length)
                    changes[idx] = (next_bg, next_cast)
            out = []
            for index in range(length):
                if index in changes:
                    nb, nc = changes[index]
                    bg = bg if nb=='.' else nb
                    actors = actors if nc=='.' else cast(nc, wardrobe)
                out.append(frame(bg, actors))
            compiled[i][version] = out
            counts['manualFrames'] += len(out)
            counts['manualVariants'] += 1
            counts['transitions'] += len(changes)
        except Exception as exc:
            raise ValueError(f'{DIRECTIONS.name}:{line_no}: {raw}') from exc

    assert seen == set(expected), set(expected)-seen
    # Conditional text isn't a full alternate scene. Inherit only the place at
    # the insertion point and do not guess which outcome or character is visible.
    # The native editor labels these fallback previews as not manually staged.
    for i, scene in story['scenes'].items():
        base = compiled[i]['text']
        for version, text, position in conditional_versions(scene):
            if position == 'before':
                anchor = 0
            elif position == 'after':
                anchor = len(base)-1
            else:
                assert position == 'here', position
                markers = [j for j,p in enumerate(paragraphs(scene['text'])) if '[тут]' in p]
                assert len(markers)==1, (i,markers)
                anchor = markers[0]
            compiled[i][version] = [dict(background=base[anchor]['background'], cast=[],
                reviewStatus='conditional_inherited') for _ in paragraphs(text)]
            counts['conditionalVariants'] += 1
            counts['conditionalFrames'] += len(compiled[i][version])
    result = {k:previous[k] for k in ('schemaVersion','storyCommit','storyVersion','storySha256')}
    assert result['storyVersion']==story['version']
    assert result['storySha256']==hashlib.sha256((ROOT/'story.json').read_bytes()).hexdigest()
    result.update(reviewRevision='manual-stage-v1', reviewSourceSha256=hashlib.sha256(DIRECTIONS.read_bytes()).hexdigest(),
                  counts=dict(counts), scenes=compiled)
    (ROOT/'cues.json').write_text(json.dumps(result,ensure_ascii=False,separators=(',',':'))+'\n')
    print(dict(counts))

if __name__ == '__main__':
    main()
