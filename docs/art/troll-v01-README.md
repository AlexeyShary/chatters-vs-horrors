# Mossback v01 — TROLL

Концепт 01-mossback, принят пользователем. Анимации ожидают художественной и технической приёмки.

Ресурсы: [`assets/sprites/monsters/troll/`](../../assets/sprites/monsters/troll/), manifest `animations.json`. Кадр 30×34, RGBA, nearest-neighbor, bottom-center; строки DOWN, LEFT, RIGHT, TOP; RIGHT зеркален LEFT, уже находится в PNG. Death — DOWN, однократно, удержание последнего кадра до удаления тела.

| key | frames/dir | directions | FPS | PNG |
|---|---:|---:|---:|---|
| idle | 2 | 4 | 2 | 60×136 |
| walk | 4 | 4 | 4 | 120×136 |
| attack | 4 | 4 | 5 | 120×136 |
| death | 4 | 1 | 4 | 120×34 |

[Лист кадров](troll-v01-preview.png) · [GIF](troll-v01-animation-preview.gif) · [На карте](monsters-v01-map-preview.png).

Новый ID и sprite_set предложены; monsters.csv не изменён. FPS визуальные; симуляция не зависит от момента кадра.
