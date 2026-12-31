#!/usr/bin/env python3
"""Pack the visual novel into android/assets/novel.

The book and the pictures live in branches of their own, about 485 MB of sources. This tool takes only what the
placement of the pictures names, shrinks it to WebP and writes one compact book.json. Nothing in
android/assets/novel is edited by hand: change the source commits below and run the tool again.

    git fetch origin claude/project-thread-vt3607 art/seventh-board-scenes
    pip install pillow      # and Chromium for the four birds, its path in CHROMIUM
    python3 android/tools/build_novel.py
"""
import io
import json
import os
import re
import shutil
import subprocess
import tempfile
from collections import Counter, defaultdict
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFont

BOOK = "cb9cca39e88912334e36deb7612a21c14c64f3fd"
ART = "a417574d"
NOVEL = "docs/story/novel/"
PLACEMENT = "novel-art/2.24/"
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "android/assets/novel"

# The last remark of the author (PLACEMENT_REVIEW_2): these evenings are in winter, the corridor showed maples.
AUTUMN_CORRIDOR = PLACEMENT + "bg/corridor.png"
WINTER_CORRIDOR = PLACEMENT + "legacy/corridor.webp"
WINTER_SCENES = ("245", "365", "369", "373")

# Who stands on the stage while speaking: the portrait and its figure, indoors and in winter clothes.
FIGURES = {name: (f"novel-art/characters/figures/{name}{room}.png", f"novel-art/characters/figures/{name}-winter{winter}.png")
           for name, room, winter in (("aya", "", ""), ("jun", "", ""), ("kei", "", ""), ("mio", "", ""), ("mori", "", ""),
                                      ("nana", "-v2", "-v2"), ("rin", "", ""), ("sota", "", ""), ("yuki", "", ""))}
# Places under the snow. Everywhere else the figures wear what they wear indoors.
WINTER_PLACES = ("2-23-bg-freight-bench", "2-23-bg-hall-steps-v2", "2-23-bg-tanabe-shop-winter-empty-v2", "2-24-bg-field",
                 "2-24-bg-rink", "2-24-bg-shrine", "2-24-bg-snow", "2-24-legacy-entry-winter",
                 "2-24-legacy-fair-market-booth", "2-24-legacy-fair-market-day", "2-24-legacy-fair-puzzle-booth",
                 "2-24-legacy-station-winter-night", "2-24-legacy-street-winter")


def git(commit, path):
    return subprocess.run(["git", "show", f"{commit}:{path}"], cwd=ROOT, check=True, capture_output=True).stdout


def paragraphs(text):
    return re.split(r"\n\s*\n", text)


def slug(path):
    name = path.removeprefix("novel-art/").rsplit(".", 1)[0]
    return re.sub(r"[^a-z0-9]+", "-", name.lower()).strip("-")


def engrave(path, image):
    """Two words that the author wants on the pictures: the diploma of scene 510 and the hook of scene 493."""
    draw = ImageDraw.Draw(image)
    font = lambda size: ImageFont.truetype(str(ROOT / "android/assets/Handjet.ttf"), size)
    width, height = image.size
    if path.endswith("/certificate.png"):
        for line, y, size in (("Присвоен", .47, .1), ("второй кю", .58, .12)):
            draw.text((width / 2, height * y), line, font=font(int(width * size)), fill="#5b4028", anchor="mm")
    elif path.endswith("/hook-v2.png"):
        draw.text((width * .565, height * .345), "9", font=font(int(width * .1)), fill="#e8dcc0", anchor="mm")
    return image


SCROLL = "novel-art/2.23/props/scroll.png"
INK_COLOUR = "#2f2a33"


def word(text, x, y, size, angle=0):
    """One word written with the big brush, its middle at x, y."""
    def write(layer):
        paper = Image.new("L", layer.size)
        font = ImageFont.truetype(str(ROOT / "android/tools/Caveat-cyrillic.ttf"), size)
        ImageDraw.Draw(paper).text((x, y), text, font=font, fill=255, anchor="mm", stroke_width=size // 28)
        return paper.rotate(angle, Image.BICUBIC, center=(x, y))
    return write


def spot(x, y, radius):
    """A drop or a blot."""
    def write(layer):
        paper = Image.new("L", layer.size)
        draw = ImageDraw.Draw(paper)
        for dx, dy, part in ((0, 0, 1), (.7, -.4, .6), (1.7, .6, .25), (-1.3, -.9, .2)):
            cx, cy, r = x + dx * radius, y + dy * radius, part * radius
            draw.ellipse((cx - r, cy - r, cx + r, cy + r), fill=255)
        return paper
    return write


def bird_with_tail(x, y):
    """The word of Mio: a round bird of a few strokes."""
    def write(layer):
        paper = Image.new("L", layer.size)
        draw = ImageDraw.Draw(paper)
        draw.arc((x - 17, y - 13, x + 17, y + 15), 0, 360, 255, 3)
        draw.line((x + 16, y - 3, x + 26, y, x + 15, y + 4), 255, 3)
        draw.ellipse((x + 5, y - 6, x + 9, y - 2), fill=255)
        draw.arc((x - 11, y - 5, x + 5, y + 9), 20, 170, 255, 3)
        for end in (-10, -3, 4):
            draw.line((x - 16, y, x - 34, y + end), 255, 3)
        for leg in (-4, 4):
            draw.line((x + leg, y + 14, x + leg, y + 22), 255, 2)
        return paper
    return write


# What appears on the scroll, by the paragraph that tells about it. The prints belong to the painted original.
INK = [
    ("474", 5, [word("ПОДПИСЬ", 365, 200, 60, 3)]),
    ("474", 6, [word("нет", 160, 416, 25), word("но спасибо", 232, 425, 20, 2)]),
    ("474", 8, [spot(498, 262, 7)]),
    ("474", 10, [word("воскресенье", 380, 254, 38, -5), word("Обедал", 212, 328, 38, 9), spot(270, 336, 8)]),
    ("474", 11, [bird_with_tail(535, 300)]),
    ("474", 12, [word("САДИСЬ", 390, 318, 54, -1)]),
    ("474", 14, [word("Вовремя", 350, 375, 36, 4)]),
    ("475", 4, None),
    ("475", 6, [word("Т", 455, 408, 60, 5), word("ут", 530, 412, 60, -6)]),
]


def scroll_stage(scene, at):
    return sum((s, p) <= (scene, at) for s, p, _ in INK)


def pack_scroll(stage, target):
    image = Image.open(io.BytesIO(git(ART, SCROLL))).convert("RGBA")
    shown = INK[:stage]
    if all(marks is not None for _, _, marks in shown):
        # The kitten has not walked there yet: clean paper from the same scroll covers the prints.
        for x, y in ((200, 200), (134, 267), (182, 346)):
            image.paste(image.crop((330, y, 330 + 66, y + 58)), (x, y))
    for _, _, marks in shown:
        for write in marks or ():
            ink = ImageChops.multiply(write(image), image.getchannel("A"))
            image.paste(INK_COLOUR, (0, 0), ink)
    image.save(target, "WEBP", quality=88, method=6)


def split_scroll(scene, frames):
    """Repeats a record of the placement at every paragraph that changes the scroll."""
    result = []
    for index, frame in enumerate(frames):
        end = frames[index + 1]["at"] if index + 1 < len(frames) else 10 ** 6
        assert "if" not in frame
        for at in [frame["at"]] + [p for s, p, _ in INK if s == scene and frame["at"] < p < end]:
            props = [f"scroll-{scroll_stage(scene, at)}" if p == slug(SCROLL) else p for p in frame["props"]]
            result.append({**frame, "at": at, "props": props})
    return result


def pack_picture(path, target):
    image = Image.open(io.BytesIO(git(ART, path)))
    flat = image.mode == "RGB" or image.convert("RGBA").getextrema()[3][0] == 255
    image = image.convert("RGB" if flat else "RGBA")
    if not flat:
        image = engrave(path, image)
    # A phone shows a background about 1280 pixels wide, and figures and things at half of its height.
    limit = 1280 if flat else 960
    if max(image.size) > limit:
        scale = limit / max(image.size)
        image = image.resize((round(image.width * scale), round(image.height * scale)), Image.LANCZOS)
    image.save(target, "WEBP", quality=84, method=6)


def pack_svg(svg, paper, target):
    """The colour of the paper hides the round corners of the drawing."""
    with tempfile.TemporaryDirectory() as folder:
        page, shot = Path(folder, "bird.html"), Path(folder, "bird.png")
        page.write_text(f"<style>*{{margin:0}}body{{background:{paper}}}</style>" + "<style>svg{display:block;width:256px;height:256px}</style>" + svg,
                        encoding="utf-8")
        subprocess.run([os.environ.get("CHROMIUM", "/opt/pw-browsers/chromium"), "--headless", "--no-sandbox",
                        "--hide-scrollbars", "--window-size=256,256", f"--screenshot={shot}", page.as_uri()],
                       check=True, capture_output=True)
        Image.open(shot).convert("RGB").crop((0, 0, 256, 256)).save(target, "WEBP", quality=90)


def cut_out(portrait, target):
    """People without a drawn figure: the portrait without its flat background, in large square pixels."""
    image = Image.open(io.BytesIO(git(ART, portrait))).convert("RGB")
    width, height = image.size
    paper = image.getpixel((2, 2))
    near = ImageChops.difference(image, Image.new("RGB", image.size, paper)).convert("RGB")
    near = near.point(lambda v: 255 if v < 30 else 0)
    flat = ImageChops.darker(ImageChops.darker(*near.split()[:2]), near.split()[2])
    # Only what is joined to the upper edge or the sides: the same colour in the clothes stays.
    for start in [(x, 0) for x in range(width)] + [(x, y) for x in (0, width - 1) for y in range(height)]:
        if flat.getpixel(start) == 255:
            ImageDraw.floodfill(flat, start, 128)
    mask = flat.point(lambda v: 0 if v == 128 else 255)
    # The background seen through the hair is not joined to the edges, but it has exactly its colour.
    exact = ImageChops.difference(image, Image.new("RGB", image.size, paper)).convert("L").point(lambda v: 0 if v < 12 else 255)
    exact.paste(255, (0, height * 2 // 5, width, height))
    mask = ImageChops.darker(mask, exact)
    # Crumbs of the background are not joined to the person.
    ImageDraw.floodfill(mask, (width // 2, height - 1), 128)
    mask = mask.point(lambda v: 255 if v == 128 else 0)
    # The drawing cuts the shoulders off at the sides: they fade instead of ending with a straight line.
    fade = 14
    for x in range(fade):
        for column in (x, width - 1 - x):
            for y in range(height):
                mask.putpixel((column, y), mask.getpixel((column, y)) * (x + 1) // (fade + 1))
    image.putalpha(mask)
    image = image.crop(image.getbbox())
    image.resize((image.width * 4, image.height * 4), Image.NEAREST).save(target, "WEBP", quality=90, method=6)


def cut_name(portrait):
    return "cut-" + portrait


def staging(scenes):
    """What the app needs to put the speaker on the stage."""
    used = {f["bg"] for scene in scenes.values() for f in scene["frames"]}
    assert used >= set(WINTER_PLACES), "A place of the figures is not in the book"
    figures = {slug(f"novel-art/characters/portraits/{name}.png"): [slug(p) for p in pair] for name, pair in FIGURES.items()}
    frames = [f for scene in scenes.values() for f in scene["frames"] + [i["frame"] for i in scene.get("inserts", []) if "frame" in i]]
    for name in sorted({p for f in frames for p in f.get("people", []) if "-portraits-" in p} - set(figures)):
        figures[name] = [cut_name(name)] * 2
    return {"figures": figures, "winter": list(WINTER_PLACES)}


def main():
    book = json.loads(git(BOOK, NOVEL + "dist/Seventh_Board_Novel.json"))
    games = json.loads(git(BOOK, NOVEL + "story_games.json"))
    plan = json.loads(git(ART, PLACEMENT + "placement.json"))["scenes"]
    cuts = json.loads(git(ART, PLACEMENT + "inserts.json"))["scenes"]
    assert set(plan) == set(book["scenes"]), "The placement does not cover the book"

    pictures, names = {}, set()

    def picture(path):
        if path not in pictures:
            pictures[path] = slug(path)
            assert pictures[path] not in names, path
            names.add(pictures[path])
        return pictures[path]

    def frame(source, scene):
        bg = source["bg"]
        if scene in WINTER_SCENES and bg == AUTUMN_CORRIDOR:
            bg = WINTER_CORRIDOR
        result = {"bg": picture(bg)}
        for key in ("people", "props"):
            if source[key]:
                result[key] = [picture(p) for p in source[key]]
        if "if" in source:
            result["if"] = source["if"]
        return result

    # Inserts bring speakers of their own. Their faces are the ones that the placement gives to the same speaker.
    faces = defaultdict(Counter)
    scenes = {}
    for key, scene in book["scenes"].items():
        parts = paragraphs(scene["text"])
        frames = []
        for source in plan[key]:
            assert parts[source["at"] - 1].startswith(source["starts"]), f"{key}: paragraph {source['at']} has moved"
            frames.append({"at": source["at"], **frame(source, key)})
            speaker = scene.get("voices", {}).get(str(source["at"] - 1))
            # The hero has a picture only in the borrowed uniform of one scene.
            if speaker and speaker[0] != "Я" and "if" not in source and len(source["people"]) == 1:
                faces["|".join(speaker)][picture(source["people"][0])] += 1
        if any(slug(SCROLL) in f.get("props", []) for f in frames):
            assert key in {s for s, _, _ in INK}, f"The scroll in {key} has no words"
            frames = split_scroll(key, frames)
        packed = {"title": scene["title"], "text": scene["text"], "frames": frames,
                  "choices": [{k: v for k, v in c.items() if v} for c in scene["choices"]]}
        for name in ("voices", "variants", "variantVoices", "sportReactions", "again", "againVoices", "eyes"):
            if scene.get(name):
                packed[name] = scene[name]
        inserts = [{k: v for k, v in x.items() if k != "when"} for x in scene.get("historyInserts", [])]
        for cut in cuts.get(key, []):
            match = [x for x in inserts if x["position"] == cut["position"] and x["text"].startswith(cut["starts"])]
            assert len(match) == 1, f"The picture of an insert in {key} fits {len(match)} inserts"
            match[0]["frame"] = frame({k: v for k, v in cut.items() if k != "if"}, key)
        if inserts:
            packed["inserts"] = inserts
        scenes[key] = packed

    for key, game in games.items():
        targets = {c["to"] for c in scenes[key]["choices"]}
        assert targets == set(game["win"]) | set(game["loss"]), f"The game of {key} and its choices differ"
        game.pop("note", None)

    pictures.pop(SCROLL)
    for pair in FIGURES.values():
        for path in pair:
            picture(path)
    card, fair = book["card"], book["fair"]
    result = {
        "version": book["version"], "start": book["start"], "scenes": scenes, "games": games,
        "glossary": book["glossary"],
        "faces": {who: seen.most_common(1)[0][0] for who, seen in sorted(faces.items())},
        "stage": staging(scenes),
        "ranks": {p["labels"][0]: p["kata"] for p in book["club"]["people"] if p["kind"] == "member"},
        "card": {"scene": card["scene"], "styles": card["styles"], "reasons": card["reasons"],
                 "birds": [[b["id"], b["name"]] for b in card["birds"]]},
        "club": book["club"], "problems": book["problems"],
        "fair": {**fair, "gifts": [{k: v for k, v in g.items() if k != "art"} for g in fair["gifts"]]},
    }

    shutil.rmtree(OUT, ignore_errors=True)
    (OUT / "art").mkdir(parents=True)
    with ProcessPoolExecutor() as pool:
        list(pool.map(pack_picture, pictures, [OUT / "art" / f"{name}.webp" for name in pictures.values()]))
        things = [("bird", x) for x in card["birds"]] + [("gift", x) for x in fair["gifts"]]
        list(pool.map(pack_svg, [x["art"] for _, x in things],
                      ["#fcf7eb" if kind == "bird" else "#efe6d2" for kind, _ in things],
                      [OUT / "art" / f"{kind}-{x['id']}.webp" for kind, x in things]))
    for stage in range(len(INK) + 1):
        pack_scroll(stage, OUT / "art" / f"scroll-{stage}.webp")
    for path, name in pictures.items():
        if cut_name(name) in {figure for pair in result["stage"]["figures"].values() for figure in pair}:
            cut_out(path, OUT / "art" / f"{cut_name(name)}.webp")
    (OUT / "rival-lines.txt").write_bytes(git(BOOK, NOVEL + "rival-lines.txt"))
    (OUT / "book.json").write_text(json.dumps(result, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    size = sum(f.stat().st_size for f in OUT.rglob("*") if f.is_file())
    print(f"{len(scenes)} scenes, {sum(len(s['frames']) for s in scenes.values())} frames, "
          f"{len(list((OUT / 'art').iterdir()))} pictures, {size / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
