# Drowned Adept v01 — DEEP_ONE

Концепт 03-drowned-adept, принят пользователем. Анимации ожидают художественной и технической приёмки.

Ресурсы: [`assets/sprites/monsters/deep_one/`](../../assets/sprites/monsters/deep_one/), manifest `animations.json`. Кадр 20×26, RGBA, nearest-neighbor, bottom-center; строки DOWN, LEFT, RIGHT, TOP; RIGHT зеркален LEFT, уже находится в PNG. Death — DOWN, однократно, удержание последнего кадра до удаления тела.

| key | frames/dir | directions | FPS | PNG |
|---|---:|---:|---:|---|
| idle | 2 | 4 | 2 | 40×104 |
| walk | 4 | 4 | 7 | 80×104 |
| attack | 4 | 4 | 8 | 80×104 |
| death | 4 | 1 | 5 | 80×26 |

[Лист кадров](deep-one-v01-preview.png) · [GIF](deep-one-v01-animation-preview.gif) · [На карте](monsters-v01-map-preview.png).

Новый ID и sprite_set предложены; monsters.csv не изменён. FPS визуальные; симуляция не зависит от момента кадра.
