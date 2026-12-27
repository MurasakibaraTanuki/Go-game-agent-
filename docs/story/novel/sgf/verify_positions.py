#!/usr/bin/env python3
"""Проверка позиций го, на которые прямо опирается текст новеллы.

001  Пять белых камней в атари: чёрные их берут, белые ставят камень внутрь,
     и одиннадцать чёрных камней остаются с одним глазом (полный перебор угла).
061  Две лестницы Мио: в первой чёрные ловят белый камень, во второй белый
     камень на один пункт ближе к центру спасает его.

Запуск: python3 sgf/verify_positions.py   (заодно пересобирает файлы .sgf)
"""
from pathlib import Path
import sys

sys.setrecursionlimit(20000)
HERE = Path(__file__).resolve().parent
L = "abcdefghijklmnopqrs"      # буквы SGF
H = "abcdefghjklmnopqrst"      # подписи на доске: без i


class Board:
    def __init__(self, n, black=(), white=()):
        self.n = n
        self.p = {**{s: "B" for s in black}, **{s: "W" for s in white}}

    def copy(self):
        b = Board(self.n)
        b.p = dict(self.p)
        return b

    def near(self, s):
        x, y = s
        return [(a, b) for a, b in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1))
                if 0 <= a < self.n and 0 <= b < self.n]

    def group(self, s):
        color, seen, libs, todo = self.p[s], {s}, set(), [s]
        while todo:
            for t in self.near(todo.pop()):
                if t not in self.p:
                    libs.add(t)
                elif self.p[t] == color and t not in seen:
                    seen.add(t)
                    todo.append(t)
        return seen, libs

    def play(self, s, color):
        """Новая доска и число снятых камней; None, если ход запрещён."""
        if s in self.p:
            return None
        b = self.copy()
        b.p[s] = color
        taken = 0
        for t in self.near(s):
            if b.p.get(t) not in (None, color):
                g, libs = b.group(t)
                if not libs:
                    taken += len(g)
                    for q in g:
                        del b.p[q]
        if not b.group(s)[1]:
            return None
        return b, taken

    def key(self):
        return frozenset(self.p.items())


def pts(text, n):
    """'a1 b2' -> координаты; a1 в левом нижнем углу."""
    return [(H.index(t[0]), int(t[1:]) - 1) for t in text.split()]


def name(s):
    return f"{H[s[0]]}{s[1] + 1}"


# --- 001 -------------------------------------------------------------------
N1 = 9
WHITE5 = pts("a1 b1 c1 a2 b2", N1)
BLACK10 = pts("a3 b3 c3 d3 d2 d1 e1 a4 b4 c4", N1)
WALL = pts("a5 b5 c5 d5 d4 e4 e3 e2 f2 f1", N1)
DAME = pts("c2", N1)[0]
CORNER = WHITE5 + [DAME]


def black_survives(board, turn, anchor, history, passed=False):
    """Могут ли чёрные не дать снять свою группу при ходах внутри угла."""
    if anchor not in board.p:
        return False
    outcomes = []
    for s in CORNER:
        r = board.play(s, turn)
        if r and r[0].key() not in history:
            res = black_survives(r[0], "W" if turn == "B" else "B", anchor, history | {r[0].key()})
            outcomes.append(res)
            if res == (turn == "B"):
                break
    want = turn == "B"
    if want not in outcomes:
        # пас; два паса подряд при неснятой группе — группа стоит
        outcomes.append(True if passed else black_survives(board, "W" if turn == "B" else "B", anchor, history, True))
    result = want if want in outcomes else not want
    return result


def check_corner():
    b = Board(N1, BLACK10, WALL + WHITE5)
    five, libs = b.group(WHITE5[0])
    assert len(five) == 5 and libs == {DAME}, "пять белых должны стоять в атари"
    after, taken = b.play(DAME, "B")
    assert taken == 5
    group, libs = after.group(DAME)
    assert len(group) == 11, len(group)
    assert libs <= set(WHITE5), "других дамэ у чёрных нет"
    # угол погиб ещё до взятия: если чёрные не берут, белые сами снимают десять камней
    _, lost = b.play(DAME, "W")
    assert lost == len(BLACK10), "без взятия белые снимают всю чёрную группу"
    alive = {}
    for s in WHITE5:
        nxt, _ = after.play(s, "W")
        alive[name(s)] = black_survives(nxt, "B", DAME, frozenset({after.key(), nxt.key()}))
    first = black_survives(after, "B", DAME, frozenset({after.key()}))
    assert alive["b1"] is False, "белый ход b1 должен убивать"
    assert first is True, "если бы внутрь первыми пошли чёрные, они бы жили"
    kills = [k for k, v in alive.items() if not v]
    print("001: чёрные сняли 5; белые убивают ходом", ", ".join(kills),
          "- погибает камней:", len(group),
          "| без взятия белые снимают:", lost)
    assert kills == ["b1"]


# --- 061 -------------------------------------------------------------------
N2 = 19


def ladder(board, stone, trail):
    """Белый камень в атари, ход белых. Возвращает (пойман, путь)."""
    group, libs = board.group(stone)
    best = None
    moves = [next(iter(libs))]
    # белые могут снять чёрный камень, стоящий в атари
    for g in group:
        for t in board.near(g):
            if board.p.get(t) == "B":
                bl = board.group(t)[1]
                if len(bl) == 1:
                    moves.append(next(iter(bl)))
    for m in dict.fromkeys(moves):
        r = board.play(m, "W")
        if not r:
            continue
        b = r[0]
        g, l = b.group(stone)
        path = trail + [("W", m)]
        if len(l) >= 3:
            return False, path
        if len(l) == 1:
            best = best or (True, path + [("B", next(iter(l)))])
            continue
        caught = None
        for a in sorted(l):
            q = b.play(a, "B")
            if not q or len(q[0].group(stone)[1]) != 1:
                continue
            res = ladder(q[0], stone, path + [("B", a)])
            if res[0]:
                caught = res
                break
            if caught is None or len(res[1]) > len(caught[1]):
                caught = res  # показываем самую длинную неудачную погоню
        if caught is None:
            return False, path
        if not caught[0]:
            return caught
        best = best or caught
    return best or (True, trail)


# Белый камень d4, ход чёрных: они дают атари и гонят белых по диагонали.
STONE = pts("d4", N2)[0]
BLACK_L = pts("c4 d3 e3", N2)
HELP_1 = pts("r13", N2)  # первая диаграмма
HELP_2 = pts("q13", N2)  # вторая: на пункт ближе к центру


def check_ladder():
    out = {}
    for tag, helper in (("1", HELP_1), ("2", HELP_2)):
        b = Board(N2, BLACK_L, [STONE] + helper)
        start = None
        for a in sorted(b.group(STONE)[1]):
            q = b.play(a, "B")
            if q and len(q[0].group(STONE)[1]) == 1:
                res = ladder(q[0], STONE, [("B", a)])
                if res[0]:
                    start = res
                    break
                if start is None or len(res[1]) > len(start[1]):
                    start = res
        out[tag] = start
        end = Board(N2, BLACK_L, [STONE] + helper)
        for c, m in start[1]:
            end = end.play(m, c)[0]
        joined = STONE in end.p and helper[0] in end.group(STONE)[0]
        print(f"061, диаграмма {tag}: белый помощник {name(helper[0])},",
              "лестница ловит" if start[0] else "белые уходят",
              f"(ходов {len(start[1])}, последний {name(start[1][-1][1])}, соединились с помощником: {'да' if joined else 'нет'})")
        out[tag] = (start, joined, helper)
    assert out["1"][0][0] is True and out["2"][0][0] is False and out["2"][1]
    last = out["1"][0][1][-1][1]
    assert max(last) >= N2 - 2 or min(last) <= 1, "лестница должна дойти до края"
    return out


# --- SGF -------------------------------------------------------------------
def sgf(n, black, white, moves, comment, last):
    co = lambda s: L[s[0]] + L[n - 1 - s[1]]
    setup = "AB" + "".join(f"[{co(s)}]" for s in black) + "AW" + "".join(f"[{co(s)}]" for s in white)
    body = "".join(f";{c}[{co(m)}]" for c, m in moves)
    return f"(;GM[1]FF[4]CA[UTF-8]SZ[{n}]{setup}PL[B]C[{comment}]{body}C[{last}])\n"


if __name__ == "__main__":
    check_corner()
    lad = check_ladder()
    (HERE / "scene_001_corner.sgf").write_text(sgf(
        N1, BLACK10, WALL + WHITE5, [("B", DAME), ("W", pts("b1", N1)[0])],
        "Сцена 001. Пять белых камней в атари, ход чёрных. В тексте угол правый нижний, здесь он зеркально отражён.",
        "Белые ставят камень в середину. У одиннадцати чёрных камней остаётся один глаз."), encoding="utf-8")
    for tag in "12":
        (res, _, helper) = lad[tag]
        (HERE / f"scene_061_ladder_{tag}.sgf").write_text(sgf(
            N2, BLACK_L, [STONE] + helper, res[1],
            f"Сцена 061. Диаграмма {tag}.",
            "Чёрные догнали белых у края." if res[0] else "Белые соединились с камнем-помощником и ушли."), encoding="utf-8")
    print("PASS")
