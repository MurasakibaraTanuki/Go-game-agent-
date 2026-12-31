# Yuki Go 0.2

Автономное приложение для игры и тренировок в го на Android. Можно сыграть с локальным KataGo, решить задачу, вернуться к сохранённой партии и разобрать варианты на доске. В архиве хранятся партии, для обмена записями используется SGF.

**Ветка `main`** содержит приложение и инструменты для его разработки. [Новелла «Пока не убраны камни»](https://github.com/MurasakibaraTanuki/Go-game-agent-/tree/claude/project-thread-vt3607/docs/story/novel) развивается отдельно. Сборка APK не использует её тексты, сценарий или читатель. [Описание интеграции 2.24](docs/story/novel/INTEGRATION.ru.md).

## С чего начать

- [Установка, Android Studio и проверки](android/README.ru.md) · [Сборки APK](https://github.com/MurasakibaraTanuki/Go-game-agent-/actions/workflows/android.yml)
- [Написать отзыв или сообщить об ошибке](feedback/README.md)
- [Планы разработки](docs/PLAN.ru.md) · [Архитектура](docs/ARCHITECTURE.md) · [Проверка моделей](docs/VALIDATION.md)

## Устройство репозитория

| Каталог | Назначение |
|---|---|
| [android](android/) | Android-клиент, ресурсы, сборка и тесты |
| [goproblemsSGF](goproblemsSGF/) | 12 937 исходных файлов задач в формате SGF |
| [configs](configs/) и [models](models/) | Конфигурации и сведения о моделях |
| [src](src/), [tests](tests/) и [scripts](scripts/) | Эталонный клиент Python, тестирование и подготовка данных |
| [docs](docs/) | Технические материалы |
| [feedback](feedback/) | Замечания по приложению и проверка исправлений |

Для изменений приложения создавайте ветку от `main` и направляйте PR обратно в `main`. Не сливайте сюда ветку книги. Отдельный эксперимент со школьным клубом остался в [черновике №4](https://github.com/MurasakibaraTanuki/Go-game-agent-/pull/4).

<details>
<summary>Desktop reference, Python tests and SGF data</summary>



## Play on desktop

Windows x64 or Debian-compatible Linux x64, AVX2/FMA CPU, Python 3.10+ with Tk. On Linux, the setup also uses `dpkg-deb`. Open a terminal in the repository and run:

```sh
python scripts/play.py --setup
python scripts/play.py
```

On Windows the Python launcher also accepts `py` in place of `python`. Setup fetches checksum-pinned engine and model files once (about 120 MB on Windows, 155 MB on Linux). Later launches open the board offline. To play White against the 3k Human SL profile with no display delay:

```sh
python scripts/play.py --color W --rank 3k --delay 0
```

Click an intersection to play. Pass with **Пас**. Press **F11** for the board and clocks alone. Click a clock or press **Esc** to return. New game starts a fresh position and cancels any pending reply. Clocks display time used by each side. Two passes end the game with KataGo's score estimate.



## Quick start (Python 3.10+)

```sh
python -m pip install -e .
python -m unittest discover -s tests -v
python -m gomasters.demo
```

The demo samples synthetic policy probabilities only. It does not play a full game. No dependencies are required for these tests. For real positions, install KataGo, a standard model, Human SL model and the matching upstream analysis config; then run:

```sh
python -m gomasters.engine --exe /path/to/katago --config /path/to/analysis_example.cfg --model /path/to/main.bin.gz --human-model /path/to/b18c384nbt-humanv0.bin.gz --rank 5k
```

The command requests the empty 19x19 board and samples a legal move from humanPolicy. The one-shot JSON probe and the persistent GTP game client were both exercised with real models. Use `--help` for more options.

## Material acquisition (online once)

```sh
python scripts/fetch_sources.py --list
python scripts/fetch_sources.py --get cwi-sgf --acknowledge-terms
python scripts/fetch_sources.py --clone katago katrain katadroid sabaki kaya igoki izis --acknowledge-terms
```

Read the source register first. Downloads are cached under external/ (ignored by Git); upstream repositories retain their history and licenses. The script records SHA-256 for archives and exact Git commit hashes for clones. It does not automatically execute third-party code or extract archives. PAGE and model weights require manual selection/download from their official pages. Check each source's terms before redistributing. Never add restricted data or multi-GB weights to normal Git history.

## SGF corpus

```sh
python -m pip install -e ".[corpus]"
python scripts/fetch_sources.py --get cwi-sgf --acknowledge-terms
python scripts/index_sgf.py external/cwi-sgf.tgz external/cwi.sqlite
```

The index streams archive members, reads main lines, excludes handicap/setup and non-19×19 games, and rebuilds a local SQLite file atomically. Its report lists duplicates and skipped records.

</details>
