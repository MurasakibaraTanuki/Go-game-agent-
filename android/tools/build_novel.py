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

from PIL import Image, ImageDraw, ImageFont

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


def pack_bird(bird, target):
    with tempfile.TemporaryDirectory() as folder:
        page, shot = Path(folder, "bird.html"), Path(folder, "bird.png")
        page.write_text("<style>*{margin:0}svg{display:block;width:256px;height:256px}</style>" + bird["art"],
                        encoding="utf-8")
        subprocess.run([os.environ.get("CHROMIUM", "/opt/pw-browsers/chromium"), "--headless", "--no-sandbox",
                        "--hide-scrollbars", "--window-size=256,256", f"--screenshot={shot}", page.as_uri()],
                       check=True, capture_output=True)
        Image.open(shot).convert("RGB").crop((0, 0, 256, 256)).save(target, "WEBP", quality=90)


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
        packed = {"title": scene["title"], "text": scene["text"], "frames": frames,
                  "choices": [{k: v for k, v in c.items() if v} for c in scene["choices"]]}
        for name in ("voices", "variants", "variantVoices", "sportReactions"):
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

    card = book["card"]
    result = {
        "version": book["version"], "start": book["start"], "scenes": scenes, "games": games,
        "glossary": book["glossary"],
        "faces": {who: seen.most_common(1)[0][0] for who, seen in sorted(faces.items())},
        "ranks": {p["labels"][0]: p["kata"] for p in book["club"]["people"] if p["kind"] == "member"},
        "card": {"scene": card["scene"], "styles": card["styles"], "reasons": card["reasons"],
                 "birds": [[b["id"], b["name"]] for b in card["birds"]]},
    }

    shutil.rmtree(OUT, ignore_errors=True)
    (OUT / "art").mkdir(parents=True)
    with ProcessPoolExecutor() as pool:
        list(pool.map(pack_picture, pictures, [OUT / "art" / f"{name}.webp" for name in pictures.values()]))
    for bird in card["birds"]:
        pack_bird(bird, OUT / "art" / f"bird-{bird['id']}.webp")
    (OUT / "book.json").write_text(json.dumps(result, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    size = sum(f.stat().st_size for f in OUT.rglob("*") if f.is_file())
    print(f"{len(scenes)} scenes, {sum(len(s['frames']) for s in scenes.values())} frames, "
          f"{len(pictures) + len(card['birds'])} pictures, {size / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
