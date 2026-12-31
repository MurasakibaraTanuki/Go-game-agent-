# Анимация загрузки в Midjourney

Есть первый и последний кадр. Midjourney делает движение между ними, ролик длится 5 секунд. Порядок по [справке Midjourney](https://docs.midjourney.com/docs/video).

1. На сайте открыть меню картинок под строкой запроса и переключить **Create** на **Video**.
2. Размер **HD**, если он есть в подписке. Иначе SD.
3. **Start frame:** `loading-1-tall`. **End frame:** `loading-3-tall`.
4. Вставить запрос.
5. Лучший ролик скачать через **Download Original**.
6. Повторить для лежачего экрана с `loading-1-wide` и `loading-3-wide`.

## Запрос

```
A single red maple leaf drifts down and lands on the center of an empty wooden go board. Where it touches, slow concentric ripples spread across the wood as if it were still water, and the board turns into a dark mirror reflecting the maple branches. The leaf floats aside and uncovers one glossy black go stone. Static camera, locked tripod shot, calm autumn dusk, soft wind in the leaves. --motion low --raw
```

Нет букв, рук и людей: название добавит приложение.

## Если не получилось

| Беда | Что сделать |
|---|---|
| Камера едет или доска плывёт | Проверить `--motion low --raw`, добавить `the board and the camera do not move` |
| Кругов почти нет | Добавить `clearly visible circular water ripples` |
| Появились лишние камни | Добавить `only one stone on the board, no other stones` |
| Линии доски кривые в конце | Взять другой вариант. Последние кадры должны совпасть с `loading-3` |
| Движение не выходит совсем | Сделать две части: от `loading-1` к `loading-2` и от `loading-2` к `loading-3` |

Проверить у готового ролика: камень один и стоит в середине доски, в конце кадр почти неподвижен. На это место ляжет буква «о».
