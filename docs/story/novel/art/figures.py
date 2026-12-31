#!/usr/bin/env python3
"""Кто стоит на экране в каждом абзаце. Из книги и расстановки художника собирает figures.json.

    git fetch origin art/seventh-board-scenes
    python3 docs/story/novel/art/figures.py

Правила словами: FIGURES.ru.md. Сам figures.json руками не править, исключения вносить в таблицы ниже.
"""
import json
import re
import subprocess
from collections import Counter
from pathlib import Path

ART = "9ab21afc450f9b742d25917e178dbc18bc58e118"
HERE = Path(__file__).resolve().parent
BOOK = HERE.parent / "dist/Seventh_Board_Novel.json"
C = "novel-art/characters/"

NAMES = {"Рин": "rin", "Нана": "nana", "Мио": "mio", "Ая": "aya", "Юки": "yuki", "Кэй": "kei", "Сота": "sota",
         "Дзюн": "jun", "Мори": "mori"}
WOMEN = {"rin", "nana", "mio", "aya", "yuki"}
FILES = {who + coat: f"{C}figures/{who}{coat}.png" for who in NAMES.values() for coat in ("", "-winter")}
FILES["nana"] = C + "figures/nana-v2.png"
FILES["nana-winter"] = C + "figures/nana-winter-v2.png"
FILES.update({
    "nana-spoon": "novel-art/2.20/props/nana-interview.png",
    "kei-bow": "novel-art/2.23/poses/kei-bow.png",
    "kei-scarf": "novel-art/2.23/poses/kei-scarf-v2.png",
    "sota-red": "novel-art/2.23/poses/sota-red-v2.png",
    "yuki-flour": "novel-art/2.23/poses/yuki-flour-v2.png",
    "hero-station": "novel-art/2.23/poses/hero-station.png",
})

# Во сколько раз крупнее или мельче обычной фигуры рисовать холст, чтобы головы вышли одного размера.
SCALE = {"kei-bow": .87, "kei-scarf": 1.15, "sota-red": 1.15, "yuki-flour": 1.15, "hero-station": 1.2}

# Места, где на героях верхняя одежда. Остальные места: комнатная.
OUTDOORS = set("""freight-bench freight hall-steps-v2 inn-yard-v2 platform roof-v2 station train tanabe-shop-v2
    tanabe-shop-winter-empty-v2 veranda-v2 baseball bureau-entrance bus-day bus-stop bus canopy concourse-evening concourse
    field forest foyer hospital-december-am ito-night ito-shop-v2 mail-van market-autumn market-dawn night-road park pond rink
    river-bench river road shrine snow station-day taxi terminus van entry_winter fair_chestnut_booth fair_market_booth
    fair_market_day fair_puzzle_booth laundry museum station_winter_night street_autumn street_winter train_winter clothes
    ramen bureau desk paper gallery-go cinema""".split())

ALL = range(1, 1000)
# Человека в комнате нет: телефон, чат, голос за стеной, темнота.
AWAY = {"235": range(1, 3), "293": range(6, 10), "311": ALL, "340": range(1, 25), "342": range(1, 7), "347": ALL, "354": ALL,
        "363": ALL, "378": ALL, "386": ALL, "396": ALL, "399": range(7, 100), "403": range(1, 4), "413": range(1, 3),
        "426": range(1, 7), "454": range(1, 9), "476": ALL, "488": range(1, 9), "489": ALL}
# Одежда или положение спорят с готовой фигурой. Пока рисунка нет, остаётся портрет у текста.
WAIT = {("414", "mori"), ("415", "mori"), ("439", "mori"), ("482", "*"), ("483", "kei"), ("484", "rin"), ("486", "*"), ("442", "rin"),
        ("443", "rin")}
# Одежда по тексту, когда место говорит другое: (сцена, кто): [(с абзаца, фигура)]. None: такой фигуры ещё нет.
WEAR = {
    ("296", "nana"): [(1, "nana-spoon")],
    ("459", "yuki"): [(1, "yuki-flour")], ("485", "yuki"): [(1, "yuki-flour")], ("490", "yuki"): [(1, "yuki-flour")],
    ("468", "kei"): [(1, "kei-bow")],
    ("471", "kei"): [(1, "kei"), (7, "kei-scarf"), (23, "kei")],
    ("488", "sota"): [(1, None), (16, "sota-red")], ("490", "sota"): [(1, "sota-red")],
    ("491", "sota"): [(1, "sota-red"), (21, None)],
    ("488", "nana"): [(1, "nana-winter"), (16, "nana")], ("491", "nana"): [(1, "nana"), (21, "nana-winter")],
    ("403", "kei"): [(1, "kei")], ("404", "kei"): [(1, "kei")], ("420", "kei"): [(1, "kei")], ("421", "kei"): [(1, "kei")],
    ("310", "kei"): [(1, "kei")], ("479", "kei"): [(1, "kei")],
    ("388", "nana"): [(1, "nana-winter"), (24, "nana")], ("389", "nana"): [(1, "nana-winter")],
    ("377", "mori"): [(1, "mori-winter")],
    ("454", "aya"): [(9, "aya-winter")],
}
# Рассказчика не показываем. Одно исключение: его переодели в китель, и это надо увидеть.
HERO = ("502", 7)
# Тёмные места: во сколько раз приглушить свет на фигуре.
SHADE = {"school-phone": .5, "school-night": .65, "cafe-night": .65, "school_closing_autumn": .65,
         "school_closing_corrected": .65, "school-pages": .65, "cafe_after_close": .7, "terminus": .8, "apartment": .8,
         "van": .8, "mail-van": .8, "night-road": .8, "corridor": .85, "well": .85, "taxi": .85, "bus": .85, "roof-v2": .85,
         "veranda-v2": .85, "station_winter_night": .85, "wardrobe-dark": .8}
# Рисунки, которые читают: рядом с ними никого не ставить.
PAPERS = ("scroll", "paper", "299-", "300-", "306-", "307-", "certificate", "later", "felt")

HOLD = 4        # столько абзацев без реплик человек ещё стоит, если о нём не говорят
LEFT = r"(уш(ёл|ла|ли)|вы(шел|шла|шли)|убежал|отош(ёл|ла)|уехал|скрыл(ся|ась)|поверну(лся|лась) и)"
END = r"(?![а-яё])"
STEMS = {"rin": "Рин", "nana": "Нан", "mio": "Мио", "aya": "А[яеию]", "yuki": "Юки", "kei": "Кэ[йяюе]", "sota": "Сот[аыеуо]",
         "jun": "Дзюн", "mori": "Мори"}


def paragraphs(text):
    return re.split(r"\n\s*\n", text)


def stem(path):
    return path.rsplit("/", 1)[1].rsplit(".", 1)[0]


def gone(text, who, alone):
    """Ушёл ли человек в этом абзаце авторской речи."""
    for sentence in re.split(r"(?<=[.!?…])\s+", text):
        if not re.search(LEFT + END, sentence):
            continue
        if re.match(rf"(\S+ ){{0,3}}{STEMS[who]}", sentence):
            return True
        if alone and re.match("Она " if who in WOMEN else "Он ", sentence):
            return True
    return False


def dress(scene, at, who, bg):
    for start, name in reversed(WEAR.get((scene, who), [])):
        if at >= start:
            return name
    return who + ("-winter" if stem(bg) in OUTDOORS else "")


def stage(scene, text, voices, frames):
    """Для каждого абзаца: слева, справа и кто из них говорит."""
    parts = paragraphs(text)
    slots, last, bg, result = [None, None], {}, None, []
    for index, part in enumerate(parts):
        at = index + 1
        frame = [f for f in frames if f["at"] <= at and "if" not in f][-1]
        speaker = NAMES.get(voices.get(str(index), [None])[0])
        if frame["bg"] != bg:
            slots, last, bg = [None, None], {}, frame["bg"]
        held = [w for w in slots if w]
        if speaker is None:
            for who in held:
                named = re.search(STEMS[who], part)
                if gone(part, who, len(held) == 1):
                    slots[slots.index(who)] = None
                elif named:
                    last[who] = max(last[who], at - HOLD + 1)
        for who in [w for w in slots if w and w != speaker]:
            if at - last[who] > HOLD:
                slots[slots.index(who)] = None
        # Развилка, где условие меняет место: кто там стоит, решает уже вставка.
        moved = any(f["at"] == at and "if" in f and f["bg"] != bg for f in frames)
        empty = (moved or "/scenes/" in bg or at in AWAY.get(scene, ()) or (scene, "*") in WAIT or
                 any(stem(p).startswith(PAPERS) for p in frame["props"]))
        if empty:
            slots, last = [None, None], {}
        elif speaker and (scene, speaker) not in WAIT and dress(scene, at, speaker, bg):
            if speaker not in slots:
                free = 0 if slots[0] is None else 1 if slots[1] is None else min((0, 1), key=lambda i: last[slots[i]])
                slots[free] = speaker
            last[speaker] = at
        shown = [name for name in (dress(scene, at, who, bg) for who in slots if who) if name]
        if (scene, at) == HERO:
            shown = ["hero-station"]
        talks = next((n for n in shown if speaker and n.split("-")[0] == speaker), None)
        result.append((shown, talks))
    return result


def main():
    book = json.loads(BOOK.read_text(encoding="utf-8"))["scenes"]
    plan = json.loads(subprocess.run(["git", "show", f"{ART}:novel-art/2.24/placement.json"], cwd=HERE, check=True,
                                     capture_output=True).stdout)["scenes"]
    scenes, seen, lines, stood = {}, Counter(), Counter(), Counter()
    for key, scene in book.items():
        records, before = [], None
        for index, (shown, talks) in enumerate(stage(key, scene["text"], scene.get("voices", {}), plan[key])):
            seen.update(shown)
            who = NAMES.get(scene.get("voices", {}).get(str(index), [None])[0])
            if who:
                lines[who] += 1
                stood[who] += talks is not None
            if (shown, talks) != before:
                records.append({"at": index + 1, "stand": shown, **({"talks": talks} if talks else {})})
                before = (shown, talks)
        scenes[key] = records
    result = {
        "placement": ART[:8],
        "files": {name: {"file": path, **({"scale": SCALE[name]} if name in SCALE else {})}
                  for name, path in sorted(FILES.items()) if seen[name]},
        "names": NAMES, "outdoors": sorted(OUTDOORS), "shade": SHADE, "alone": sorted(k for k, v in AWAY.items() if v is ALL),
        "scenes": scenes,
    }
    text = json.dumps(result, ensure_ascii=False, indent=1)
    text = re.sub(r"\{\s+\"at\": (\d+),\s+\"stand\": \[([^\]]*)\](,\s+\"talks\": \"[^\"]+\")?\s+\}",
                  lambda m: f'{{"at": {m[1]}, "stand": [{" ".join(m[2].split())}]' + (", " + m[3].split(None, 1)[1] if m[3] else "") + "}", text)
    (HERE / "figures.json").write_text(text + "\n", encoding="utf-8")
    assert json.loads(text) == result
    print(f"{len(scenes)} сцен, {sum(map(len, scenes.values()))} записей")
    print("реплик с фигурой:", sum(stood.values()), "из", sum(lines.values()), {w: f"{stood[w]}/{lines[w]}" for w in lines})
    print(dict(seen.most_common()))


if __name__ == "__main__":
    main()
