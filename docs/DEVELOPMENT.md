# Разработка

Приложение написано на Java без сторонних библиотек. KataGo запускается отдельным процессом. Имя пакета `org.gomasters.mobile` менять нельзя: иначе обновление не встанет поверх установленной версии.

## Карта кода

Все классы лежат в `android/src/org/gomasters/mobile`.

| Часть | Классы |
|---|---|
| Главный экран, партия и разбор | `MainActivity`, `HomeDashboard`, `MobileScreens`, `BoardFrame`, `GameDialog` |
| Доска | `Goban`, `PixelBoard`, `Tatami`, `Atmosphere`, `BoardAppearance` |
| Движок | `GoEngine` (ходы соперника), `PositionAnalysis` (разбор) |
| Правила и запись | `GameRecord`, `ReviewTree`, `BoardInsights`, `GameTiming` |
| Сводка и графики | `ReviewSummary`, `Timeline`, `GameChart`, `CoachText`, `BalanceBar` |
| Соперники | `RivalTalk`, `YukiTalk`, `Counting`, `SeatView`, `SpeechBubble`, `SchoolClub`, `ClubMember` |
| Сад и школа | `SchoolScene`, `PixelFlow`, `Season`, `SchoolDay`, `SchoolFrame` |
| Задачи | `PuzzleScreen`, `PuzzleLibrary`, `PuzzleCatalog` |
| Новелла | `Novel` (книга и правила), `NovelClub` (клуб, ярмарка, задачи), `Json`, `NovelScreen`, `NovelClubScreen`, `NovelArt` |
| Партии новеллы | `StoryGame`, `MatchClock`, `NovelMatch` |
| Профиль и архив | `LocalProfiles`, `GameArchive`, `PlayerStats`, `PlayerRating`, `RatingChart` |

`SchoolStory` хранит соперников и старые сюжетные сцены. Сцены скрыты флагом `SchoolClub.STORY`, новелла ими не пользуется.

Другие важные файлы в `android`: `game.cfg` и `analysis.cfg` — настройки KataGo для партии и разбора, `models.py` — адреса и контрольные суммы сетей.

## Проверки

| Команда | Что делает |
|---|---|
| `bash android/tests/preflight.sh` | Тесты логики и компиляция, меньше минуты. Нужны JDK 17 и `ANDROID_HOME` |
| `python3 android/tests/device.py` | Полная партия и разбор на эмуляторе или чистом телефоне, без сети |
| `python3 android/verify_apk.py <APK>` | Состав APK и контрольные суммы сетей |

Если приложение уже установлено, `device.py` останавливается. Флаг `--reset-existing` разрешает удалить его вместе с данными.

## Сборка на GitHub

Workflow [Android APK](../.github/workflows/android.yml) собирает движок для ARM64 и x86_64, затем APK, и проверяет его на эмуляторе. В рабочей ветке он запускается вручную:

```sh
gh workflow run android.yml --ref claude/tatami-landscape-speed
```

APK появляются в разделе Artifacts, только если все проверки прошли:

- `GoMasters-Android` — полная версия с нейросетями.
- `Koyo-Go-Update` — та же сборка без нейросетей. При первом запуске партии приложение копирует сети в своё хранилище, обновление поверх их не трогает. Если сеть в `models.py` заменена, нужна полная версия: приложение само об этом скажет.

## Подпись

Android обновляет приложение, только если подпись совпадает с установленной. Без постоянного ключа каждая сборка получает временный.

Ключ добавлен 28 декабря 2026, им подписаны сборки начиная с 0.2.1056. Если секрет пропадёт, его нужно создать заново:

1. Откройте [секреты репозитория](https://github.com/MurasakibaraTanuki/Go-game-agent-/settings/secrets/actions) → New repository secret.
2. Имя: `ANDROID_KEYSTORE_BASE64`. Значение: вся строка из файла ключа.
3. Запустите сборку. На её странице должно быть «подписана постоянным ключом».

Версии до 0.2.1056 перед обновлением нужно удалить, более новые обновляются поверх. Ключ хранится вне репозитория, храните его копию: с другим ключом обновить приложение нельзя. SHA-256 сертификата постоянного ключа:

`49:40:FA:BD:C7:4B:7C:38:E1:7A:04:C8:B4:1A:B2:46:B8:52:D8:B3:5F:94:D3:3A:A7:93:0E:67:18:63:E2:FF`

## Android Studio

Нужны JDK 17 и Android SDK 37. Скачайте и распакуйте `GoMasters-Android` из GitHub, затем выполните:

```sh
python android/prepare_studio.py <APK> <SHA256SUMS>
```

Команда достаёт из APK движок и сети в `external/android-studio`. После этого откройте корень репозитория и запустите модуль `android`.

## Каталог задач

Приложение читает готовый `android/assets/go-problems.bin`. Исходные SGF лежат в `main`, в папке `goproblemsSGF`. Чтобы пересобрать каталог:

```sh
mkdir -p build/catalog
git archive --format=tar.gz -o build/problems.tar.gz origin/main goproblemsSGF
javac --release 8 -encoding UTF-8 -d build/catalog \
  android/src/org/gomasters/mobile/{GameRecord,PuzzleLibrary,PuzzleCatalog}.java \
  android/tools/BuildPuzzleCatalog.java
java -cp build/catalog org.gomasters.mobile.BuildPuzzleCatalog build/problems.tar.gz build/go-problems.bin
```

## Новелла

Приложение читает готовые `android/assets/novel/book.json` и `art/*.webp`. Их собирает инструмент из закреплённых коммитов веток с текстом и рисунками. Сами файлы правят в тех ветках, не в приложении:

```sh
git fetch origin claude/project-thread-vt3607 art/seventh-board-scenes
python3 android/tools/build_novel.py
```

Нужны Pillow и Chromium (птицы анкеты и призы ярмарки нарисованы в SVG, путь задаётся переменной `CHROMIUM`). Надписи на свитке сцен 474 и 475 инструмент пишет шрифтом Caveat (лицензия OFL, файл рядом с инструментом, в APK не входит). Чтобы взять новую редакцию, поменяйте `BOOK` и `ART` в начале файла.

`Novel` повторяет правила эталонного читателя `reader_template.html`. `NovelTest` сверяет с ним текст, имена говорящих, таблицу кубка и выборы во всех 510 сценах по записи `android/tests/novel-walks.txt`. `NovelPlayTest` так же повторяет 16 прохождений подряд с тренировками, ярмаркой, задачами, короткими версиями и промоткой по записи `novel-play.txt`. После смены редакции запись обновляется:

```sh
git show origin/claude/project-thread-vt3607:docs/story/novel/dist/Seventh_Board_Novel.html > build/novel.html
node android/tools/novel_walks.js build/novel.html android/tests/novel-walks.txt android/tests/novel-play.txt
```

Снимки экранов новеллы с эмулятора лежат в артефакте сборки `Novel-screens`.

## Версии

KataGo 1.18.2 (`fd0723fd`), Android NDK 27.2.12479018, рецепт сборки ARM64 из [Masame](https://github.com/Slymaster/masame) (`1915ecad`). Лицензии попадают в APK, в папку `assets/notices`.
