"""Play and review an offline game on an Android emulator or test phone."""
import argparse
import json
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PACKAGE = "org.gomasters.mobile"
CUTOUT = "com.android.internal.display.cutout.emulation.tall"
UI_DUMP = "/data/local/tmp/go-window.xml"


def adb(*args, check=True):
    return adb_result(*args, check=check).stdout


def adb_result(*args, check):
    return subprocess.run(["adb", *args], capture_output=True, encoding="utf-8", errors="replace", check=check)


def snapshot():
    adb("shell", "rm", "-f", UI_DUMP)
    dump = adb_result("shell", "uiautomator", "dump", UI_DUMP, check=False)
    raw = adb("shell", "cat", UI_DUMP, check=False)
    try:
        nodes = list(ET.fromstring(raw).iter("node"))
    except ET.ParseError:
        nodes = []
    return nodes, (dump.stderr or dump.stdout).strip()


def fullscreen_confirmation(nodes):
    system_nodes = [node for node in nodes if node.get("package") == "com.android.systemui"]
    if any(node.get("text") == "Viewing full screen" for node in system_nodes):
        return next((node for node in system_nodes if node.get("text") == "Got it"), None)
    return None


def wait_for(predicate, timeout=100):
    start = time.monotonic()
    while True:
        nodes, diagnostic = snapshot()
        confirmation = fullscreen_confirmation(nodes)
        if confirmation is not None:
            center(confirmation)
        else:
            for node in nodes:
                if predicate(node):
                    return node
        if time.monotonic() - start >= timeout:
            break
        time.sleep(.25)
    labels = [(node.get("text"), node.get("content-desc")) for node in nodes]
    raise AssertionError(f"Timed out waiting for UI: {labels}. UI dump: {diagnostic}")


def board(fragment):
    return wait_for(lambda n: n.get("content-desc", "").startswith("Доска го") and fragment in n.get("content-desc"))


def label(text, timeout=100):
    return wait_for(lambda n: text in n.get("text", ""), timeout=timeout)


def exact(text, timeout=100):
    return wait_for(lambda n: text.casefold() in (n.get("text", "").casefold(),
                    n.get("content-desc", "").casefold()), timeout=timeout)


def menu(text):
    center(wait_for(lambda n: n.get("content-desc")=="Меню партии"))
    center(exact(text))


def bounds(node):
    return list(map(int, re.findall(r"-?\d+", node.get("bounds"))))


def tap(x, y):
    adb("shell", "input", "tap", str(round(x)), str(round(y)))


def center(node):
    l,t,r,b=bounds(node)
    tap((l+r)/2,(t+b)/2)


def open_home():
    adb("shell", "am", "start", "-W", "-n", PACKAGE + "/.MainActivity")
    label("Koyo Go")


def lowest_frame(picture):
    """The lowest line of pixels crossed by the bright frames of buttons."""
    width, height, pixels = picture
    for y in range(height - 1, -1, -1):
        line = pixels[y * width * 4:(y + 1) * width * 4]
        if sum(max(line[i:i + 3]) > 90 for i in range(0, len(line), 4)) > .4 * width:
            return y
    return 0


def check_no_bars():
    """The last row of buttons reaches the lower edge, where the bar of the phone would be.
    It is measured on the picture: the bounds in a UI dump are cut by an emulated camera."""
    picture = screenshot()
    gap = picture[1] - lowest_frame(picture)
    print(f"The review ends {gap} of {picture[1]} pixels above the lower edge.", flush=True)
    if gap >= .04 * picture[1]:
        sketch(picture)
        raise AssertionError("There is an empty strip below the review")


def check_drawing(area):
    """The board must really reach the screen: look for the colour of wood."""
    adb("shell", "dumpsys", "gfxinfo", PACKAGE, "reset")
    time.sleep(5)
    report = adb("shell", "dumpsys", "gfxinfo", PACKAGE)
    for line in report.splitlines():
        if line.startswith(("Total frames", "Janky frames:", "50th percentile", "90th percentile")):
            print(line, flush=True)
    raw = subprocess.run(["adb", "exec-out", "screencap"], capture_output=True, check=True).stdout
    width, height = (int.from_bytes(raw[i:i + 4], "little") for i in (0, 4))
    header = len(raw) - width * height * 4
    left, top, right, bottom = area
    colours = []
    for step in range(200):
        x = left + (right - left) * (40 + step % 20) // 100
        y = top + (bottom - top) * (40 + step // 10) // 100
        at = header + (y * width + x) * 4
        colours.append(tuple(raw[at:at + 3]))
    wood = sum(r > 120 and r > g > b for r, g, b in colours)
    print(f"Wood on {wood} of 200 board samples, for example {colours[0]}.", flush=True)
    assert wood >= 120, colours[:20]


def scroll_to_start(text="Начать партию"):
    for _ in range(7):
        nodes, _ = snapshot()
        for node in nodes:
            if node.get("text") == text:
                center(node)
                return
        for node in nodes:
            if node.get("scrollable") == "true":
                left, top, right, bottom = bounds(node)
                x = str(left + (right - left) // 25)
                adb("shell", "input", "swipe", x, str(top + 3 * (bottom - top) // 4),
                    x, str(top + (bottom - top) // 4), "300")
                break
    raise AssertionError(f"{text} was not reachable")


def check_puzzles():
    center(wait_for(lambda n: n.get("content-desc")=="Задачи" and n.get("clickable")=="true"))
    label("Доступно задач: 12088")
    center(exact("Решать"))
    board("Координаты показаны.")
    adb("shell", "input", "keyevent", "4")
    adb("shell", "input", "keyevent", "4")
    label("Koyo Go")


def rotate(quarter):
    adb("shell", "settings", "put", "system", "accelerometer_rotation", "0")
    adb("shell", "settings", "put", "system", "user_rotation", str(quarter))


def screenshot():
    raw = subprocess.run(["adb", "exec-out", "screencap"], capture_output=True, check=True).stdout
    width, height = (int.from_bytes(raw[i:i + 4], "little") for i in (0, 4))
    return width, height, raw[len(raw) - width * height * 4:]


def sketch(picture):
    """The screen in letters: the pictures of a failed run are not always at hand."""
    width, height, pixels = picture
    print(f"Screen {width} x {height}", flush=True)
    for y in range(0, height - 7, 8):
        line = ""
        for x in range(0, width - 4, 5):
            light = max(max(pixels[(v * width + u) * 4:(v * width + u) * 4 + 3])
                        for v in range(y, y + 8, 2) for u in range(x, x + 5))
            line += " .:-=+*#%@"[light * 9 // 255]
        print("|" + line, flush=True)


def drawn_middle(node, density, picture):
    """The height at which the words of a row are really drawn, relative to its middle, in dp."""
    width, height, pixels = picture
    left, top, right, bottom = bounds(node)
    reach = bottom - top
    rows = []
    for y in range(max(0, top - reach), min(height, bottom + reach)):
        line = pixels[(y * width + left) * 4:(y * width + right) * 4]
        if sum(min(line[i], line[i + 1]) > 200 and line[i + 2] > 160 for i in range(0, len(line), 4)) > 3:
            rows.append(y)
    middle = (top + bottom) / 2
    # Neighbouring rows are in the picture as well: take the words closest to the middle.
    groups, last = [], None
    for y in rows:
        if last is None or y - last > 6 * density:
            groups.append([])
        groups[-1].append(y)
        last = y
    return min(((g[0] + g[-1]) / 2 - middle for g in groups), key=abs) / density if groups else 99


def check_menu():
    """Every line of the game menu is drawn where it is touched and does what it says."""
    density = int(re.findall(r"\d+", adb("shell", "wm", "density"))[-1]) / 160
    center(wait_for(lambda n: n.get("content-desc") == "Меню партии"))
    label("Подсчёт очков")
    time.sleep(1)
    # Words, not the cross and not the faded lines.
    nodes = [n for n in snapshot()[0] if len(n.get("text")) > 1
             and n.get("clickable") == "true" and n.get("enabled") == "true"]
    assert len(nodes) >= 10, [n.get("text") for n in nodes]
    picture = screenshot()
    shifts = [drawn_middle(node, density, picture) for node in nodes]
    for node, shift in zip(nodes, shifts):
        print(f"  {node.get('text')}: {node.get('bounds')}, drawn {shift:+.1f} dp from the middle", flush=True)
    failures = []
    if max(map(abs, shifts)) >= 8:
        failures.append("The lines are drawn away from the place where they are touched")
        sketch(picture)
    back = lambda: adb("shell", "input", "keyevent", "4")
    back()
    label("Ваш ход")
    for line, result in (("Подсчёт очков", "с учётом коми"), ("Баланс позиции", "%"), ("Перейти в 3D", None),
                         ("Перейти в 2D", None), ("Режим фокуса", None), ("Выйти из фокуса", "Ваш ход"),
                         ("Сдаться", "Партия завершится"), ("Просмотр партии / SGF", "2 / 2"),
                         ("Ввод и отображение", "‹  Назад"), ("Новая партия", "‹  Назад")):
        try:
            menu(line)
            if line.startswith("Перейти"):
                wait_for(lambda n: n.get("content-desc", "").startswith("Доска го")
                         and ("3D-доска." in n.get("content-desc")) == ("3D" in line), timeout=30)
            elif result:
                label(result, timeout=30)
            if line in ("Подсчёт очков", "Сдаться", "Просмотр партии / SGF", "Ввод и отображение", "Новая партия"):
                back()
            elif line == "Баланс позиции":
                center(exact("Закрыть"))
            # The card of the home screen says "Ваш ход" as well, the button exists only in the game.
            wait_for(lambda n: n.get("content-desc") == "Меню партии", timeout=30)
            if line != "Режим фокуса":
                label("Ваш ход", timeout=30)
            print(f"  {line}: works", flush=True)
        except AssertionError as error:
            failures.append(line)
            print(f"  {line}: FAILED {error}", flush=True)
            back()
    assert not failures, failures


def check_landscape():
    """The game survives rotation and the board takes the full height of a wide screen."""
    # The camera lies on the left in a wide window, as on many phones.
    print(adb("shell", "cmd", "overlay", "enable", CUTOUT, check=False), flush=True)
    rotate(1)
    try:
        def wide(node):
            if not node.get("content-desc", "").startswith("Доска го"):
                return False
            left, top, right, bottom = bounds(node)
            return right - left > bottom - top and "Ходов: 2." in node.get("content-desc")
        left, top, right, bottom = bounds(wait_for(wide))
        label("Ваш ход")
        menu_button = bounds(wait_for(lambda n: n.get("content-desc") == "Меню партии"))
        assert menu_button[0] >= right, "The side panel covers the board"
        check_menu()
    finally:
        rotate(0)
        adb("shell", "cmd", "overlay", "disable", CUTOUT, check=False)
    wait_for(lambda n: n.get("content-desc", "").startswith("Доска го")
             and bounds(n)[3] - bounds(n)[1] > bounds(n)[2] - bounds(n)[0])
    label("Ваш ход")


def ask_yuki(answer):
    center(exact("Сёко"))
    center(exact(answer))


def remember_game():
    """Yuki opens the archive, and the player chooses a game there."""
    ask_yuki("Давай вспомним партию")
    label("Завершённые партии")
    center(label("Сёко · "))


def check_update(apk):
    """An update without the networks goes over the installed app and still has an opponent."""
    adb("shell", "am", "force-stop", PACKAGE)
    print("Update:", adb("install", "-r", str(apk)).strip(), flush=True)
    open_home()
    remember_game()
    board("Ходов: 2.")
    center(exact("Закрыть"))
    adb("shell", "input", "keyevent", "4")
    center(exact("Новая партия"))
    scroll_to_start()
    label("Ваш ход")
    left, top, right, bottom = bounds(board("Ходов: 0."))
    x, y = (left + right) / 2, (top + bottom) / 2
    tap(x, y)
    board("Выбран пункт")
    tap(x, y)
    board("Ходов: 2.")
    print("Passed the update without networks: the old game is there and the opponent replies.", flush=True)


def check_wide_home():
    """On its side the home screen shows all entries at once."""
    adb("shell", "cmd", "overlay", "enable", CUTOUT, check=False)
    rotate(1)
    try:
        wait_for(lambda n: n.get("text") == "История" and bounds(n)[0] > 300)
        time.sleep(1)
        nodes = snapshot()[0]
        for name in ("Koyo Go", "Сёко", "Новая партия", "Настройки", "История", "Профиль"):
            node = next((n for n in nodes if n.get("text") == name), None)
            assert node is not None, f"{name} is not visible on the wide home screen"
            print(f"  {name}: {node.get('bounds')}", flush=True)
    finally:
        rotate(0)
        adb("shell", "cmd", "overlay", "disable", CUTOUT, check=False)
    print("Passed the wide home screen.", flush=True)


NOVEL = f"/data/data/{PACKAGE}/shared_prefs/novel.xml"
SHOTS = Path("android/out/novel")


def picture(name):
    """Kept with the results of the run: the words of a dump do not show how a page looks."""
    SHOTS.mkdir(parents=True, exist_ok=True)
    with (SHOTS / f"{name}.png").open("wb") as file:
        subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=file, check=True)


def open_novel(path, step, match="", rank="5k", **more):
    """Opens the book at a place that would take hours to read to. Needs a root shell, as on a plain emulator."""
    adb("shell", "am", "force-stop", PACKAGE)
    owner = adb("shell", "stat", "-c", "%u:%g", f"/data/data/{PACKAGE}").strip()
    strings = {"path": path, "name": "Tester", "rank": rank, "match": match, **more}
    lines = [f'<string name="{key}">{value}</string>' for key, value in strings.items() if value]
    lines += ['<int name="seed" value="7" />', f'<int name="step" value="{step}" />']
    file = Path("android/out/novel.xml")
    file.write_text("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>" + "".join(lines) + "</map>\n", encoding="utf-8")
    adb("push", str(file), NOVEL)
    adb("shell", "chown", owner, NOVEL)
    adb("shell", "chmod", "660", NOVEL)
    adb("shell", "restorecon", NOVEL)
    file.unlink()
    open_home()
    center(exact("История"))
    exact("Меню новеллы")
    time.sleep(1.5)


def place_stone(expected):
    """The middle of an empty small or large board, then the replies of everybody else."""
    label("Ваш ход")
    left, top, right, bottom = bounds(board("Ходов: 0."))
    x, y = (left + right) / 2, (top + bottom) / 2
    tap(x, y)
    board("Выбран пункт")
    tap(x, y)
    board(f"Ходов: {expected}.")


def reach(predicate):
    """Scrolls a long page down to the first clickable node that fits."""
    for _ in range(14):
        nodes = snapshot()[0]
        found = [n for n in nodes if n.get("clickable") == "true" and predicate(n)]
        if found:
            return found[0]
        for node in nodes:
            if node.get("scrollable") == "true":
                left, top, right, bottom = bounds(node)
                x, high = str(left + (right - left) // 25), bottom - top
                adb("shell", "input", "swipe", x, str(top + 7 * high // 10), x, str(top + 3 * high // 10), "400")
                break
        time.sleep(.6)
    raise AssertionError("The node was not reachable")


def button(text):
    center(reach(lambda n: n.get("text", "").casefold().startswith(text.casefold())))


def text_mark(text):
    """The hash that Novel keeps for a text it has shown, as a signed number of base 36."""
    value = 2166136261
    for unit in range(0, len(data := text.encode("utf-16-le")), 2):
        value = ((value ^ int.from_bytes(data[unit:unit + 2], "little")) * 16777619) & 0xffffffff
    value -= (value >> 31) << 32
    digits, rest = "", abs(value)
    while rest:
        rest, digit = divmod(rest, 36)
        digits = "0123456789abcdefghijklmnopqrstuvwxyz"[digit] + digits
    return ("-" if value < 0 else "") + (digits or "0")


def check_club():
    """Everything between the scenes: training, the fair, a problem, a present, short versions and free play."""
    book = json.loads(Path("android/assets/novel/book.json").read_text(encoding="utf-8"))
    open_novel("001,008", 99)
    picture("evening")
    button("Потренироваться в клубе")
    label("Свободная доска")
    picture("club")
    rotate(1)
    time.sleep(1.5)
    picture("club-wide")
    rotate(0)
    time.sleep(1)
    button("Сота")
    label("Сила: 3 кю")
    picture("club-before")
    button("Время: 30 мин")
    label("Время на игрока")
    picture("club-time")
    center(exact("Готово"))
    label("Время: 30 мин")
    button("Сесть за доску")
    # The colour is drawn, so the first move may belong to the rival.
    label("Ваш ход")
    left, top, right, bottom = bounds(board("19 на 19"))
    before = moves()
    for _ in range(2):
        tap((left + right) / 2, (top + bottom) / 2)
        time.sleep(1)
    wait_for(lambda n: n.get("text", "").startswith("Ваш ход") and moves() == before + 2)
    picture("club-game")
    menu("Отложить партию")
    label("Незаконченная партия")
    button("Продолжить партию")
    board(f"Ходов: {before + 2}.")
    label("Ваш ход")
    menu("Прервать партию")
    center(wait_for(lambda n: n.get("text", "").casefold() == "прервать" and n.get("clickable") == "true"))
    label("После партии")
    picture("club-after")
    reach(lambda n: n.get("text", "").casefold() == "сыграть ещё раз")
    label("прервано: 1")
    # The page after a game survives the end of the process.
    adb("shell", "am", "force-stop", PACKAGE)
    open_home()
    center(exact("История"))
    label("После партии")
    button("Другой соперник")
    label("Свободная доска")

    button("Решить задачу")
    board("9 на 9")
    time.sleep(1)
    picture("problem")
    rotate(1)
    time.sleep(1.5)
    picture("problem-wide")
    rotate(0)
    time.sleep(1)
    solve(next(p for p in book["problems"] if p["place"] == "club"))
    picture("problem-solved")
    button("Следующая задача")
    label("Задача 2")
    adb("shell", "input", "keyevent", "4")
    label("Свободная доска")

    open_novel("001,230", 99, club="g:candy:0:win:0:1,g:candy:0:win:0:1,g:candy:0:win:0:1,")
    button("Пройтись по ярмарке")
    label("Жетонов: 6")
    picture("fair")
    gift = min(book["fair"]["gifts"], key=lambda g: g["cost"])
    prize = reach(lambda n: n.get("content-desc", "").startswith(gift["name"] + ". "))
    picture("prizes")
    center(prize)
    label("К прилавкам")
    picture("gift")
    button("К прилавкам")
    label(f"Жетонов: {6 - gift['cost']}")

    # Known texts: the first scene is short, and the way to the next choice can be skipped.
    first = book["scenes"]["001"]["text"]
    open_novel("001", 0, readBefore=text_mark(first))
    exact("Показать сцену целиком")
    picture("short")
    button("Показать сцену целиком")
    assert not any(n.get("text", "").casefold() == "показать сцену целиком" for n in snapshot()[0]), "The short version is still there"
    texts = [scene["text"] for scene in book["scenes"].values()]
    texts += [insert["text"] for scene in book["scenes"].values() for insert in scene.get("inserts", [])]
    known = ",".join(map(text_mark, texts))
    open_novel("001,188,236,237", 0, readBefore=known)
    button("Промотать знакомое")
    label("Промотано:")
    picture("skipped")

    open_novel("001,474", 9)
    picture("scroll")
    open_novel("001,475", 6)
    picture("scroll-cat")
    open_novel("001,205", 99)
    button("Свободная игра")
    label("Свои")
    picture("free-play")
    adb("shell", "input", "keyevent", "4")
    exact("Меню новеллы")
    print("Passed the club, the fair, a problem, a present, short versions, skipping and free play.", flush=True)


def moves():
    for node in snapshot()[0]:
        found = re.search(r"Ходов: (\d+)\.", node.get("content-desc", ""))
        if found:
            return int(found[1])
    return -1


def solve(problem):
    """The only right move is the first point of the middle column. Taps above the board do nothing."""
    assert problem["answer"] == 4, "Another problem comes first now"
    left, top, right, bottom = bounds(board("9 на 9"))
    # A wrong move first: the middle of the board is too far away.
    tap((left + right) / 2, (top + bottom) / 2)
    label("слишком далеко")
    button("Попробовать ещё раз")
    step = min(right - left, bottom - top) / 24
    y = top + step / 2
    while y < (top + bottom) / 2:
        tap((left + right) / 2, y)
        time.sleep(.5)
        if any(problem["solved"][:30] in n.get("text", "") for n in snapshot()[0]):
            return
        y += step
    raise AssertionError("The right move is not accepted")


def check_novel():
    center(exact("История"))
    exact("Меню новеллы")
    # The arrow appears when the paragraph is written to the end.
    more = exact("Дальше")
    first = snapshot()[0]
    words = [n.get("text") for n in first if len(n.get("text", "")) > 30]
    assert words, "The first scene has no text"
    # A tap in the middle of the writing shows the whole paragraph and stays on it.
    center(more)
    picture("typing")
    center(more)
    exact("Дальше")
    picture("typed")
    scene = json.loads(Path("android/assets/novel/book.json").read_text(encoding="utf-8"))["scenes"]["001"]["text"]
    second = re.split(r"\n\s*\n", scene)[1]
    assert any(n.get("text") == second for n in snapshot()[0]), "The tap skipped a paragraph that was being written"
    center(exact("Дальше"))
    exact("Дальше")
    later = max((n.get("text", "") for n in snapshot()[0]), key=len)
    assert later not in words, "A tap does not turn the page"
    adb("shell", "am", "force-stop", PACKAGE)
    open_home()
    center(exact("История"))
    label(later)
    picture("start")
    adb("root")
    time.sleep(2)
    adb("wait-for-device")
    if adb("shell", "id", "-u").strip() != "0":
        print("No root shell: the games of the novel are not checked.", flush=True)
        adb("shell", "input", "keyevent", "4")
        return
    places = {"speaker": ("001", 4), "form": ("001,188,236", 99), "teams": ("001,014,141", 99),
              "table": ("001,014,143,144,146,148,150,151,153,154,156,157,162", 99),
              "certificate": ("001,496,498,503,504,507,508,510", 2), "note": ("001,299", 1), "clock": ("001,306", 10),
              "pose": ("001,468", 0), "listens": ("001,302", 4), "winter": ("001,416", 1), "guest": ("001,473", 2),
              "chat": ("001,311", 3), "painting": ("001", 1), "long": ("001,340", 0), "speaker-thing": ("001,496", 1), "choices": ("001", 99), "game": ("001,030", 99)}
    for name, (path, step) in places.items():
        open_novel(path, step)
        picture(name)
        rotate(1)
        time.sleep(1.5)
        picture(name + "-wide")
        rotate(0)
        time.sleep(1)
    # The tests run without animations. Here they are slow, to see things and people come softly.
    adb("shell", "settings", "put", "global", "animator_duration_scale", "10")
    for name, (path, step) in {"fade-person": ("001", 3), "fade-place": ("001", 0)}.items():
        open_novel(path, step)
        time.sleep(4)
        center(exact("Дальше"))
        picture(name)
    adb("shell", "settings", "put", "global", "animator_duration_scale", "0")
    # A small board: one move, a pause in the text, the same position again, resignation.
    open_novel("001,318", 99, "318:null:Дзюн;true;0,0,5,5,0,-1;")
    center(exact("Сесть за доску"))
    board("9 на 9")
    place_stone(2)
    picture("small-board")
    adb("shell", "am", "force-stop", PACKAGE)
    open_home()
    center(exact("История"))
    center(exact("Продолжить партию"))
    label("Ваш ход")
    board("Ходов: 2.")
    menu("К тексту новеллы")
    center(exact("Продолжить партию"))
    board("Ходов: 2.")
    label("Ваш ход")
    menu("Сдаться")
    center(wait_for(lambda n: n.get("text", "").casefold() == "сдаться" and n.get("clickable") == "true"))
    label("Поражение")
    picture("small-board-end")
    center(exact("Дальше"))
    exact("Меню новеллы")
    assert not any("за доску" in n.get("text", "") for n in snapshot()[0]), "The finished game is offered again"
    print("Passed the 9x9 game of the novel.", flush=True)
    # Four players: two rivals and the partner answer one move.
    open_novel("001,014,143", 99, "143:Сота:Рин,Нана;true;0,0,5,5,0,-1;")
    center(exact("Сесть за доску"))
    place_stone(4)
    label("Ваш ход")
    picture("pairs")
    rotate(1)
    time.sleep(2)
    picture("pairs-wide")
    rotate(0)
    menu("К тексту новеллы")
    exact("Продолжить партию")
    check_club()
    adb("shell", "input", "keyevent", "4")
    label("Новая партия")
    print("Passed the novel: reading, restore, pages in both orientations and a pair game.", flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk", type=Path, default=Path("android/out/GoMasters-Android.apk"))
    parser.add_argument("--reset-existing", action="store_true",
                        help="allow deleting the existing Go Masters game and app settings")
    args = parser.parse_args()
    if not args.apk.is_file():
        parser.error(f"APK not found: {args.apk}")

    paths = adb("shell", "pm", "path", PACKAGE, check=False)
    installed = any(line.startswith("package:") for line in paths.splitlines())
    if installed and not args.reset_existing:
        parser.error("Go Masters is already installed. Use a clean test device or pass --reset-existing.")
    if installed:
        adb("install", "-r", str(args.apk))
        if adb("shell", "pm", "clear", PACKAGE).strip() != "Success":
            raise RuntimeError("Could not clear Go Masters data on the test device")
    else:
        adb("install", str(args.apk))

    airplane_on = adb("shell", "settings", "get", "global", "airplane_mode_on").strip() == "1"
    try:
        if not airplane_on:
            adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
        assert adb("shell", "settings", "get", "global", "airplane_mode_on").strip() == "1"
        open_home()
        # A clean installation begins with the club application.
        center(exact("Аватарка 2"))
        center(wait_for(lambda n: n.get("class") == "android.widget.EditText"))
        adb("shell", "input", "text", "Tester")
        adb("shell", "input", "keyevent", "111")
        label("Tester")
        scroll_to_start("Поступить в школу")
        label("Новая партия")
        check_puzzles()
        center(exact("Новая партия"))
        scroll_to_start()
        label("Ваш ход")
        board("3D-доска.")
        menu("Перейти в 2D")
        l,t,r,b=bounds(board("Ходов: 0."))
        x,y=(l+r)/2,(t+b)/2
        tap(x,y)
        board("Выбран пункт: K10.")
        # Choose a neighbor after zoom and commit it with a second tap there.
        x+=min(r-l,b-t)*2.6/20.7
        tap(x,y)
        candidate=board("Выбран пункт: L10.")
        assert "Ходов: 0." in candidate.get("content-desc")
        tap(x,y)
        board("Ходов: 2.")
        center(wait_for(lambda n: n.get("content-desc")=="Меню партии"))
        center(label("Режим фокуса"))
        board("Ходов: 2.")
        nodes, diagnostic = snapshot()
        assert nodes, diagnostic
        assert not any("Меню" in n.get("text","") for n in nodes)
        assert not any(n.get("content-desc")=="Часы партии" for n in nodes)
        center(wait_for(lambda n: n.get("content-desc")=="Меню партии"))
        center(exact("Часы партии"))
        label("Ход чёрных")
        center(exact("Закрыть"))
        center(wait_for(lambda n: n.get("content-desc")=="Меню партии"))
        center(label("Выйти из фокуса"))
        label("Ваш ход")
        adb("shell","am","force-stop",PACKAGE)
        open_home()
        ask_yuki("Продолжить партию")
        label("Ваш ход")
        board("Ходов: 2.")
        check_menu()
        check_landscape()
        print("Passed landscape rotation and the menu of the game.", flush=True)
        check_drawing(bounds(board("Ходов: 2.")))
        print("Passed offline cold start, touch preview, adjustment, confirmation, real Human SL reply, focus and restore.", flush=True)
        menu("Сдаться")
        center(exact("Отмена"))
        label("Ваш ход")
        menu("Сдаться")
        center(wait_for(lambda n: n.get("text","").casefold()=="сдаться" and n.get("clickable")=="true"))
        label("Сохранить партию в архив?")
        center(exact("Да"))
        label("Чёрные сдались")
        label("Ключевые моменты",timeout=390)
        center(exact("Винрейт"))
        exact("График вероятности победы чёрных")
        exact("Закрыть")
        check_no_bars()
        center(exact("Закрыть"))
        label("Партия завершена · вы сдались")
        adb("shell","am","force-stop",PACKAGE)
        open_home()
        remember_game()
        board("Ходов: 2.")
        center(wait_for(lambda n:n.get("content-desc")=="Предыдущий ход"))
        board("Ходов: 1.")
        center(exact("Спросить тренера"))
        label("После хода 1")
        label("Я бы сыграла",timeout=390)
        center(exact("Карта"))
        exact("Скрыть")
        center(wait_for(lambda n:n.get("text","").startswith("A · ")))
        label("Исходная позиция")
        center(exact("▶"))
        label("1 /")
        board("Ходов: 2.")
        center(exact("Закрыть"))
        center(exact("Закрыть"))
        center(exact("Закрыть"))
        label("Завершённые партии")
        adb("shell", "input", "keyevent", "4")
        label("Новая партия")
        label("Koyo Go")
        print("Passed resignation, restore, move review, native KataGo analysis, ownership and variation navigation.",flush=True)
        check_wide_home()
        check_novel()
        update = args.apk.with_name("GoMasters-Update.apk")
        if update.is_file():
            check_update(update)
    except Exception:
        Path("android/out").mkdir(parents=True,exist_ok=True)
        Path("android/out/device-logcat.txt").write_text(adb("logcat","-d","-t","1500",check=False), encoding="utf-8")
        Path("android/out/device-ui.xml").write_text(adb("shell","cat",UI_DUMP,check=False), encoding="utf-8")
        with open("android/out/device-screen.png","wb") as file:
            subprocess.run(["adb","exec-out","screencap","-p"],stdout=file,check=False)
        raise
    finally:
        if not airplane_on:
            adb("shell", "cmd", "connectivity", "airplane-mode", "disable", check=False)


if __name__ == "__main__":
    main()
