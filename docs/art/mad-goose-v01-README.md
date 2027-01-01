# White Fury v01 — MAD_GOOSE

Концепт 01-white-fury, принят пользователем. Анимации ожидают художественной и технической приёмки.

Ресурсы: [`assets/sprites/monsters/mad_goose/`](../../assets/sprites/monsters/mad_goose/), manifest `animations.json`. Кадр 18×20, RGBA, nearest-neighbor, bottom-center; строки DOWN, LEFT, RIGHT, TOP; RIGHT зеркален LEFT, уже находится в PNG. Death — DOWN, однократно, удержание последнего кадра до удаления тела.

| key | frames/dir | directions | FPS | PNG |
|---|---:|---:|---:|---|
| idle | 2 | 4 | 3 | 36×80 |
| walk | 4 | 4 | 10 | 72×80 |
| attack | 4 | 4 | 12 | 72×80 |
| death | 4 | 1 | 6 | 72×20 |

[Лист кадров](mad-goose-v01-preview.png) · [GIF](mad-goose-v01-animation-preview.gif) · [На карте](monsters-v01-map-preview.png).

Новый ID и sprite_set предложены; monsters.csv не изменён. FPS визуальные; симуляция не зависит от момента кадра.
