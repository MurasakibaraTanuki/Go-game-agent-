# Список звуков

01.01.2027. Просьба владельца книги: составить список, сами звуки сделать нейросетью. Это первый вариант. Запросы написаны на английском, их можно вставлять в генератор без правки.

**Как включать**

- **Фон места** идёт по кругу, пока на экране этот задник. Задник каждой строки указан в [таблице кадров](../dist/Staging.ru.md). При смене задника фон плавно меняется примерно за секунду. Если группа та же, фон не прерывается.
- **Разовый звук** звучит один раз вместе с указанной строкой.
- **Большая иллюстрация** (`cg-…`) своего фона не имеет, продолжается прежний.
- Фон тихий: голосов разобрать нельзя, слов в записи нет. Для фона, разовых звуков и музыки нужны отдельные регуляторы громкости.
- Фон записывать длиной 40–60 секунд, чтобы конец сходился с началом.

## Фон мест

| № | Что слышно | Задники | Запрос |
|---|---|---|---|
| a1 | Учебный зал: камни ложатся на доски, кто-то шуршит бумагой, изредка шёпот | `school_autumn`, `school-day-autumn`, `school-sunday-autumn`, `school-review-autumn`, `school_winter_corrected`, `hall_…`, `corridor…` потише | quiet go club room, wooden go stones placed on boards now and then, paper rustle, soft indistinct murmur, warm small room, seamless loop |
| a2 | Тот же зал в дождь | `school_rain`, `rice-question`, `corner-five` | the same go club room, steady autumn rain on windows, rare stone clicks, seamless loop |
| a3 | Зал после занятия: почти тихо, гудит батарея, тикают часы | `school_closing_autumn`, `school_empty_…`, `school_half_lit_…`, `school_seventh_close_…`, `last-lamp`, `ninth-board` | empty classroom at night, faint radiator hum, slow wall clock, distant street, seamless loop |
| a4 | Кафе: посуда, вода в раковине, негромкий разговор за стеной | `cafe_autumn`, `cafe-forms`, `cafe_window_…`, `cafe-day-autumn`, `291-cafe-v4` | small neighborhood cafe in the evening, cups and saucers, tap water, muffled voices, no music, seamless loop |
| a5 | Пустое кафе: холодильник, дождь или снег за окном | `cafe_empty_…`, `cafe-after-close-autumn`, `cafe_window_late`, `cafe-rain-door` | closed cafe at night, refrigerator hum, light rain outside, seamless loop |
| a6 | Квартира героя: тишина, гул дома, редкая машина внизу | `apartment`, `home`, `hero-kitchen`, `box-later` | quiet small apartment at night, distant traffic, faint building hum, seamless loop |
| a7 | Контора: клавиатуры, принтер, телефоны вдалеке | `office…`, `river-office-v2` с рекой за окном | quiet office, keyboards, distant printer, air conditioning, seamless loop |
| a8 | Осенняя улица: листья, велосипед, далёкая электричка | `street_autumn`, `street-autumn-day`, `park`, `pond` | quiet japanese residential street in autumn, dry leaves, distant commuter train, seamless loop |
| a9 | Зимняя улица: шаги по снегу вдалеке, глухо | `street_winter`, `snow`, `night-road`, `freight…` с ветром | snowy night street, muffled city, soft wind, seamless loop |
| a10 | Поезд: стук колёс, покачивание | `train…` | inside a local train, steady rail clatter, slight rattle, no announcements, seamless loop |
| a11 | Вокзал и платформа: ветер, далёкие шаги, объявление без слов | `platform…`, `rail-hall-v2`, `station…`, `concourse…` | small railway station, footsteps, indistinct echoing announcement, wind, seamless loop |
| a12 | Автобус | `bus`, `bus-day`, `taxi`, `van` с выключенным мотором | old country bus interior, low engine, rattling window, seamless loop |
| a13 | Баня: вода, пар, эхо | `bath…`, `hot-trough`, `river-club-v2` с котлом за стеной | wooden public bath, dripping water, echo, low boiler hum, seamless loop |
| a14 | Прачечная: крутится один барабан | `laundry…`, `pencil-numbers` | coin laundry at night, one dryer tumbling, fluorescent hum, seamless loop |
| a15 | Больница: шаги, тележка, писк прибора вдалеке | `hospital…`, `clinic` | quiet hospital corridor, distant cart, soft beep far away, seamless loop |
| a16 | Подвал с открытым микрофоном: люди на стульях, покашливание, фонит колонка | `well…` | small basement comedy club between acts, chairs creak, coughs, faint speaker hum, seamless loop |
| a17 | Спортзал на турнире: сотни камней, эхо | `gym…`, `hall-steps-v2` с дождём | large gymnasium go tournament, hundreds of stones clicking, echo, whispers, seamless loop |
| a18 | Ярмарка: толпа, жаровня с каштанами | `fair_…`, `market…` | outdoor autumn fair, crowd murmur, roasting chestnuts crackle, seamless loop |
| a19 | Горы: ветер, капли с веток, птица вдалеке | `road`, `misty-road-empty`, `inn-yard-v2`, `veranda-v2` | foggy mountain road, dripping branches, soft wind, one distant bird, seamless loop |
| a20 | Дом на ночь: половицы, сверчок в печи, чьё-то дыхание | `inn-…`, `candle-circle` | old wooden inn at night, floorboards settle, stove crackle, seamless loop |
| a21 | Крыша ночью: ветер, город внизу | `roof-v2` | city rooftop at night, light wind, very distant traffic, seamless loop |
| a22 | Река: вода, утки | `river…` на улице | slow river embankment, water, ducks, seamless loop |
| a23 | Домашняя кухня: плита, посуда | `kei-kitchen`, `aya-kitchen-…`, `yuki-mother-kitchen`, `rin-family-table`, `mori-kitchen-v3` | home kitchen, simmering pot, plates, quiet room, seamless loop |
| a24 | Пекарня ночью: печь, тесто о стол | `bakery-night`, `inn-kitchen-night-v2` | small bakery before dawn, oven hum, dough on wooden table, seamless loop |
| a25 | Магазин Ито: холодильники, лампа | `ito-…` | tiny convenience store at night, refrigerators, fluorescent hum, seamless loop |
| a26 | Лавка Танабэ и музей: часы, пол | `tanabe-…`, `museum`, `bureau…` | old shop interior, several quiet clocks, creaking floor, seamless loop |

Если задника нет в таблице, оставлять фон той же сцены или тишину.

## Разовые звуки

| № | Звук | Где | Запрос |
|---|---|---|---|
| s1 | Чёрный камень на доску | 001, 024, 128, 142 и каждый ход в партии | single slate go stone placed firmly on a thick wooden board, close, dry |
| s2 | Белый камень, чуть звонче | 023, 068 и партии | single shell go stone placed on a wooden board, close, slightly brighter |
| s3 | Крышка на чашу | 010, 141, 299, 389 | wooden lid put on a go stone bowl, soft |
| s4 | Камень падает в чашу | 162, 172 | one go stone dropped into a wooden bowl with other stones |
| s5 | Дверь школы скрипит | 001 | old wooden door opens with a short creak |
| s6 | Дверь хлопнула вдалеке | 364, 442 | door shuts down the hallway |
| s7 | Колокольчик над дверью лавки | 439, 491 | small shop door bell, one ring |
| s8 | Шахматные часы: кнопка и писк | 081, 087, кубок 143, 148, 153, турнир | chess clock button press; separate: short electronic beep |
| s9 | Сообщение в телефоне | 363, 396, 432, 488 и все сцены с перепиской | soft phone message vibration on a table |
| s10 | Телефонный звонок | 340, 426 | old style phone ring, two rings |
| s11 | Струя воды, потом тишина | 476 | water jet spraying under a sink, then tap closes and drips |
| s12 | Чайник закипел и щёлкнул | 472 | electric kettle boils and clicks off |
| s13 | Чайная ложка по чашке | 296 | teaspoon taps a cup three times |
| s14 | Сахарница упала | 437 | glass sugar bowl falls on a table, sugar scatters, no shatter |
| s15 | Поезд трогается и уходит | 293, 322, 376, 473, 501 | local train leaves the platform |
| s16 | Двери поезда | 375, 501 | train doors close with a soft hiss |
| s17 | Редкие хлопки, потом дружные | 393 редкие, 434 дружные | small audience: a few polite claps; separate: warm applause of thirty people |
| s18 | Микрофон фонит | 393, 447 | short soft microphone feedback |
| s19 | Кривой удар храмового колокола, потом ровный низкий гул | 379 | temple bell struck badly, clank turns into long low ringing |
| s20 | Котёнок | 424, 425 | newborn kitten, one tiny meow |
| s21 | Карандаш по бумаге | 480, там по звуку ищут Мио | pencil sketching on paper in fog, faint, from the left behind |
| s22 | Упавшие карточки | 393 | small stack of paper cards falls on the floor |
| s23 | Кусок мела по доске | 332 | chalk writes one digit on a blackboard |
| s24 | Сушилка для рук | 409 | loud hand dryer in an empty corridor, stops |
| s25 | Фургон почты или рабочий фургон: дверь | 405 | van sliding door |

## Музыка

Музыку обещал сам владелец книги. Здесь только места, где она нужна. Мелодии без слов, одна тема на рояле, остальные из неё.

| № | Где | Какая |
|---|---|---|
| m1 | Загрузка и главный экран | главная тема, спокойная, один рояль |
| m2 | Обычный вечер в школе | та же тема легче, можно не включать всё время |
| m3 | Партия | почти ничего: редкие ноты, не мешает думать |
| m4 | Кубок и городской турнир | тема быстрее, с ритмом |
| m5 | Ночь, разговор вдвоём: 431, 465, 484, 485 | тема медленно, очень тихо |
| m6 | Поиски: 302–307, 488–490 | одна низкая нота, без мелодии |
| m7 | Ссора и тишина после неё: 436–438 | без музыки до конца 437, в 438 тема возвращается |
| m8 | Большие иллюстрации | короткий фрагмент темы, 10–15 секунд |
| m9 | Последние страницы: 172, 291–294 | главная тема целиком |
