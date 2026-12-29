# Анимированные переходы новеллы

Короткие заставки для важных моментов. Обычные переходы между 295 сценами делаются кодом: мягкая смена фона, затемнение, гаснущие лампы.

## Готово

| Заставка | Файл | Где использовать |
|---|---|---|
| Поезд отходит, перрон пустеет | [`station-departure.mp4`](station-departure.mp4), 5,2 секунды, без звука | Вокзал зимой, отъезд |

Вариант выбрал автор. Камера стоит на месте, поэтому заставку можно включать прямо поверх фона:

- первый кадр повторяет фон `station_winter.webp`;
- последний кадр сохранён как [`station-empty.webp`](station-empty.webp), тот же вокзал без поезда. На нём можно продолжать сцену.

Заставка пропускается касанием. В приложение пока не встроена.

## Следующая: вход в школу

Первый кадр: [`source/school-door-start.png`](source/school-door-start.png).

Дверь на нём исправлена. В исходном фоне `entry_winter.webp` ручка была у косяка, а петли на свободном краю. Теперь ручка на свободном краю, петли не видны. Новый фон: [`entry_winter.webp`](entry_winter.webp), им нужно заменить старый в `android/assets/novel/backgrounds/`.

> The camera glides slowly and smoothly forward, straight towards the open door of the school, passes under the snowy roof and moves through the doorway into the warm golden light inside, until the glow of the room fills the whole picture. Light snow falls gently outside. The lanterns glow steadily, warm reflections shimmer on the wet stone path. The building, the door, the stone lantern and the bushes keep their shape. Detailed 16-bit pixel art, crisp square pixels, clean dark outlines, same colours as the first frame. No people, no text, no shaking. --motion low --raw

## Как делать новые

1. Взять готовый фон без героев и увеличить вдвое.
2. Загрузить его в Midjourney как Start frame. Loop не включать.
3. В запросе сначала описать камеру, потом одно главное движение, потом то, что не должно меняться. В конце поставить `--motion low --raw`.
4. Сделать несколько вариантов: камера не всегда слушается.
5. Проверить по кадрам: не плывёт ли фон, не меняются ли предметы.

Запрос, которым сделан поезд, первый кадр [`source/station-start.png`](source/station-start.png):

> The camera is completely still, locked on a tripod. The train slowly starts moving forward along its track towards the viewer, gradually speeds up and leaves the picture past the right edge, until the last carriage is gone and only the empty snowy tracks remain. Light snow falls gently and evenly. The lamps glow steadily, their warm reflections shimmer softly on the wet platform. The station, the bench, the bushes and the houses do not move or change. Detailed 16-bit pixel art, crisp square pixels, clean dark outlines, same colours as the first frame. No camera movement, no zoom, no people, no text. --motion low --raw

Оригиналы видео лежат в [`source/`](source/).
