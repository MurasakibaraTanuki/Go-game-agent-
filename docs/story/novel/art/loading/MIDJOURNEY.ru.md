# Анимация загрузки в Midjourney

**Отложено 31.12.2026.** Владелец книги вернётся к загрузке позже.

Ролик уже готов: [стоячий](pixel-loading-tall.mp4) и [лежачий](pixel-loading-wide.mp4). Midjourney нужен, только если хочется живее движения. Он рисует плавно и может размыть пиксели, поэтому после него нужен шаг 6. Порядок по [справке Midjourney](https://docs.midjourney.com/docs/video).

Кадры брать только с началом `pixel-`. Старые гладкие не подходят.

1. На сайте открыть меню картинок под строкой запроса и переключить **Create** на **Video**.
2. Размер **HD**, если он есть в подписке. Иначе SD.
3. **Start frame:** `pixel-loading-1-tall`. **End frame:** `pixel-loading-3-tall`.
4. Вставить запрос.
5. Лучший ролик скачать через **Download Original** и прислать автору.
6. Автор вернёт ему чёткие пиксели: 12 кадров в секунду, 270 × 585 точек, палитра начального кадра, увеличение в 4 раза без сглаживания.
7. Для лежачего экрана то же с `pixel-loading-1-wide` и `pixel-loading-3-wide`, рисунок 468 × 216, увеличение в 5 раз.

## Запрос

```
16-bit pixel art game animation, crisp square pixels, hard edges, limited color palette, dark outlines, frame-by-frame sprite animation. A single red maple leaf falls onto the center of an empty wooden go board on a veranda in a Japanese autumn garden. Where it touches, pixel ripples spread in rings across the board as if it were water, and the board turns into dark teal water reflecting red maple branches. The leaf floats aside and uncovers one black go stone. Static camera, the garden stays still, only the pond glints and branches sway slightly. No blur, no smooth gradients. --motion low --raw
```

Нет букв, рук и людей: название добавит приложение.

## Если не получилось

| Беда | Что сделать |
|---|---|
| Картинка стала гладкой, как мультфильм | Добавить в начало `retro SNES pixel art, visible pixel grid`. Лёгкую мягкость уберёт шаг 6 |
| Камера едет или доска плывёт | Проверить `--motion low --raw`, добавить `the board and the camera do not move` |
| Кругов почти нет | Добавить `clearly visible circular water ripples` |
| Появились лишние камни | Добавить `only one stone on the board, no other stones` |
| Линии доски кривые в конце | Взять другой вариант. Последние кадры должны совпасть с `pixel-loading-3` |
| Движение не выходит совсем | Сделать две части: от `pixel-loading-1` к `pixel-loading-2` и от `pixel-loading-2` к `pixel-loading-3` |

Проверить у готового ролика: камень один и стоит на своём месте, в конце кадр почти неподвижен. На это место ляжет буква «о».
