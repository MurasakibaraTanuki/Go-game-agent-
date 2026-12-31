#!/usr/bin/env python3
"""Кто стоит на экране в каждом абзаце и с каким лицом. Из книги, расстановки художника и moods.txt
собирает figures.json и сводку FACES.ru.md.

    git fetch origin art/seventh-board-scenes
    python3 docs/story/novel/art/figures.py

Правила словами: FIGURES.ru.md. Сам figures.json руками не править: лица менять в moods.txt, исключения вносить в
таблицы ниже.
"""
import json
import re
import subprocess
from collections import Counter, defaultdict
from pathlib import Path

ART = "5275174ce5c8bb651b546313091d069cc1d7f327"
HERE = Path(__file__).resolve().parent
BOOK = HERE.parent / "dist/Seventh_Board_Novel.json"
C = "novel-art/characters/"

NAMES = {"Рин": "rin", "Нана": "nana", "Мио": "mio", "Ая": "aya", "Юки": "yuki", "Кэй": "kei", "Сота": "sota",
         "Дзюн": "jun", "Мори": "mori"}
WOMEN = {"rin", "nana", "mio", "aya", "yuki"}
FILES = {who + coat: f"{C}figures/{who}{coat}.png" for who in NAMES.values() for coat in ("", "-winter")}
FILES["nana"] = C + "figures/nana-v2.png"
FILES["nana-winter"] = C + "figures/nana-winter-v2.png"
# Лица: первое слово обычное, остальные из moods.txt. У Наны и Дзюна обычная фигура смеётся, поэтому обычное лицо у них calm.
FACES = {
    "rin": {"1": "азарт", "2": "расстроена"}, "nana": {"0": "подмигивает", "1": "обида", "2": "без серёг"},
    "mio": {"1": "удивлена", "2": "радость"}, "aya": {"1": "спохватилась", "2": "волосы распущены"},
    "yuki": {"1": "интерес", "2": "задело"}, "kei": {"1": "обижен", "2": "рад"}, "sota": {"1": "считает", "2": "смеётся"},
    "jun": {"0": "смеётся", "1": "удивлён", "2": "обижен"}, "mori": {"1": "доволен", "2": "недоволен"},
}
CALM = {"nana", "jun"}
LETTERS = dict(zip("RNMAYKSDO", NAMES.values()))
for name in [f"{who}{coat}-{mood}" for who in NAMES.values() for coat in ("", "-winter") for mood in
             ("12" + ("c" if who in CALM else ""))]:
    name = name.replace("-c", "-calm")
    FILES[name] = f"{C}figures/{name}.png"
# Рисунок с ошибкой ждёт исправления. Имя в данных уже верное, а файл пока обычный: потом поменять только эту строку.
REDRAW = {"rin-2": "rin", "rin-winter-2": "rin-winter"}
FILES.update({name: FILES[usual] for name, usual in REDRAW.items()})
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


def moods():
    """Из moods.txt: {место: {(кто, абзац): лицо}} и {место: [(кто, с, по, лицо)]} для отрезков."""
    said, spans = defaultdict(dict), defaultdict(list)
    for line in (HERE / "moods.txt").read_text(encoding="utf-8").splitlines():
        if not line.strip() or line[0] == "#":
            continue
        place, *marks = line.split()
        assert place not in said and place not in spans, f"{place}: вторая строка"
        for mark in marks:
            code, numbers = mark.split(":")
            who, mood = LETTERS[code[0]], code[1:]
            assert mood in FACES[who], f"{place}: нет лица {code}"
            for number in numbers.split(","):
                if "-" in number:
                    start, end = number.split("-")
                    spans[place].append((who, int(start), int(end or 999), mood))
                else:
                    assert (who, int(number)) not in said[place], f"{place}: {mark}"
                    said[place][who, int(number)] = mood
    return said, spans


def look(name, mood):
    """Имя фигуры с лицом. Особые позы лица не меняют."""
    who = name.split("-")[0]
    if name not in (who, who + "-winter") or mood == "0":
        return name
    return f"{name}-{mood}" if mood else name + ("-calm" if who in CALM else "")


def stage(scene, text, voices, frames, said, spans, host=None):
    """Для каждого абзаца: слева, справа и кто из них говорит. host: абзац сцены, у которого стоит вставка."""
    parts = paragraphs(text)
    slots, last, bg, faces, result = [None, None], {}, None, {}, []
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
        here = host or at
        moved = any(f["at"] == at and "if" in f and f["bg"] != bg for f in frames)
        empty = (moved or "/scenes/" in bg or here in AWAY.get(scene, ()) or (scene, "*") in WAIT or
                 any(stem(p).startswith(PAPERS) for p in frame["props"]))
        if empty:
            slots, last = [None, None], {}
        elif speaker and (scene, speaker) not in WAIT and dress(scene, here, speaker, bg):
            if speaker not in slots:
                free = 0 if slots[0] is None else 1 if slots[1] is None else min((0, 1), key=lambda i: last[slots[i]])
                slots[free] = speaker
            last[speaker] = at
            faces[speaker] = said.get((speaker, at))
        shown = []
        for who in [w for w in slots if w]:
            span = next((m for w, start, end, m in spans if w == who and start <= here <= end), None)
            name = dress(scene, here, who, bg)
            if name:
                shown.append(look(name, span or (faces.get(who) if last[who] else None)))
        faces = {who: face for who, face in faces.items() if who in slots}
        if host is None and (scene, at) == HERO:
            shown = ["hero-station"]
        talks = next((n for n in shown if speaker and n.split("-")[0] == speaker), None)
        result.append((shown, talks))
    return result


def asides(scene, data, plan):
    """Всё, что показывают кроме основного текста: ключ, текст, голоса и абзац сцены, на фоне которого это идёт."""
    count = len(paragraphs(data["text"]))
    here = next((i for i, p in enumerate(paragraphs(data["text"]), 1) if p.strip() == "[тут]"), 1)
    for index, item in enumerate(data.get("historyInserts") or []):
        yield f"i{index}", item["text"], item.get("voices", {}), {"before": 1, "here": here, "after": count}[item["position"]]
    for outcome, text in (data.get("variants") or {}).items():
        yield f"v{outcome}", text, data["variantVoices"].get(outcome, {}), 1
    if data.get("again"):
        yield "a", data["again"], data.get("againVoices", {}), 1
    for index, item in enumerate(data.get("eyes") or []):
        yield f"e{index}", item["text"], item.get("voices", {}), 1


def records(staged):
    result, before = [], None
    for at, (shown, talks) in enumerate(staged, 1):
        if (shown, talks) != before:
            result.append({"at": at, "stand": shown, **({"talks": talks} if talks else {})})
            before = (shown, talks)
    return result


def summary(book, said, spans):
    """Сводка: сцена, абзац, кто, с каким лицом и первые слова реплики."""
    people = {who: name for name, who in NAMES.items()}
    lines = ["# Лица по сценам", "", "Файл собирает `figures.py` из `moods.txt`, руками не править.", "",
             "Здесь только особые выражения. Номер перед именем: абзац сцены. Чего здесь нет, говорится с обычным лицом: у Наны и "
             "Дзюна это спокойное `calm`, у остальных исходная фигура. Лицо держится, пока человек слушает, и меняется на его "
             "следующей реплике. Пальто в уличных местах выбирается само."]
    titles = {"i": "вставка", "v": "после исхода", "a": "при повторном чтении", "e": "глазами героя, пересказ"}
    for key, scene in book.items():
        extra = {f"{key}/{tag}": (text, tag) for tag, text, _, _ in asides(key, scene, None)}
        for place, text, tag in [(key, scene["text"], "")] + [(p, t, tag) for p, (t, tag) in extra.items()]:
            rows = [(at, who, mood, at) for (who, at), mood in said.get(place, {}).items()]
            rows += [(start, who, mood, end) for who, start, end, mood in spans.get(place, [])]
            if not rows:
                continue
            title = scene.get("title") or ""
            lines += ["", f"**{key}**" + (f" {title}" if title and not tag else "") +
                      (f", {titles[tag[0]]} `{tag}`" if tag else ""), ""]
            parts = paragraphs(text)
            for at, who, mood, end in sorted(rows):
                words = re.sub(r"\s+", " ", parts[at - 1]).strip(" «»")
                words = words if len(words) < 61 else words[:60].rsplit(" ", 1)[0] + "…"
                where = f"{at}" if end == at else f"с {at} до конца" if end == 999 else f"с {at} по {end}"
                lines.append(f"- {where}, {people[who]}, {FACES[who][mood]}: {words}")
    (HERE / "FACES.ru.md").write_text("\n".join(lines) + "\n", encoding="utf-8")


def main():
    book = json.loads(BOOK.read_text(encoding="utf-8"))["scenes"]
    plan = json.loads(subprocess.run(["git", "show", f"{ART}:novel-art/2.24/placement.json"], cwd=HERE, check=True,
                                     capture_output=True).stdout)["scenes"]
    said, spans = moods()
    scenes, inserts, seen, lines, stood, spoken, left = {}, {}, Counter(), Counter(), Counter(), Counter(), set(said)
    wrong = []
    for key, scene in book.items():
        texts = [(key, scene["text"], scene.get("voices", {}), None)]
        texts += [(f"{key}/{tag}", text, voices, host) for tag, text, voices, host in asides(key, scene, plan)]
        for place, text, voices, host in texts:
            for who, at in said.get(place, {}):
                if NAMES.get(voices.get(str(at - 1), [None])[0]) != who:
                    wrong.append(f"{place}, абзац {at}: говорит не {who}")
            left.discard(place)
            frames = plan[key]
            if host:
                frames = [{**[f for f in frames if f["at"] <= host and "if" not in f][-1], "at": 1}]
                if key == "291" and host > 2:   # место зависит от исхода, но всегда в помещении
                    frames[0]["bg"] = "indoors/school"
            staged = stage(key, text, voices, frames, said.get(place, {}), spans.get(key, []), host)
            for index, (shown, talks) in enumerate(staged):
                seen.update(shown)
                spoken.update([talks] if talks else [])
                who = NAMES.get(voices.get(str(index), [None])[0])
                if who and not host:
                    lines[who] += 1
                    stood[who] += talks is not None
            if host is None:
                scenes[key] = records(staged)
            elif any(shown for shown, _ in staged):
                inserts[place] = records(staged)
    assert not wrong, "\n".join(wrong)
    assert not left, f"нет таких мест: {left}"
    result = {
        "placement": ART[:8],
        "files": {name: {"file": path, **({"scale": SCALE[name]} if name in SCALE else {})}
                  for name, path in sorted(FILES.items()) if seen[name]},
        "names": NAMES, "outdoors": sorted(OUTDOORS), "shade": SHADE, "alone": sorted(k for k, v in AWAY.items() if v is ALL),
        "scenes": scenes, "asides": inserts,
    }
    text = json.dumps(result, ensure_ascii=False, indent=1)
    text = re.sub(r"\{\s+\"at\": (\d+),\s+\"stand\": \[([^\]]*)\](,\s+\"talks\": \"[^\"]+\")?\s+\}",
                  lambda m: f'{{"at": {m[1]}, "stand": [{" ".join(m[2].split())}]' + (", " + m[3].split(None, 1)[1] if m[3] else "") + "}", text)
    (HERE / "figures.json").write_text(text + "\n", encoding="utf-8")
    assert json.loads(text) == result
    summary(book, said, spans)
    print(f"{len(scenes)} сцен, {sum(map(len, scenes.values()))} записей, {len(inserts)} вставок")
    print("реплик с фигурой:", sum(stood.values()), "из", sum(lines.values()), {w: f"{stood[w]}/{lines[w]}" for w in lines})
    print("не пригодились:", sorted(set(FILES) - set(seen)))
    print(dict(sorted(spoken.items())))


if __name__ == "__main__":
    main()
