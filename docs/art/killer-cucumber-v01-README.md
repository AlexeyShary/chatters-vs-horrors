# Огурец убийца — Pickle Stabber v01

ID (предложение): `KILLER_CUCUMBER`. Принятый концепт: `killer-cucumber-01-pickle-stabber`.

Путь `sprites/monsters/killer_cucumber` относительно `assets/`. Размер кадра 18×24, 44 кадра.

| key | frames/dir | directions | FPS | PNG |
|---|---:|---:|---:|---|
| idle | 2 | 4 | 3 | 36×96 |
| walk | 4 | 4 | 9 | 72×96 |
| attack | 4 | 4 | 10 | 72×96 |
| death | 4 | 1 | 5 | 72×24 |

[Manifest](../../assets/sprites/monsters/killer_cucumber/animations.json) · [Лист](./killer-cucumber-v01-preview.png) · [GIF](./killer-cucumber-v01-animation-preview.gif).

Порядок DOWN, LEFT, RIGHT, TOP; death — DOWN, один проход и удержание последнего кадра. Опора — центр нижней границы кадра, RGBA, nearest-neighbor. RIGHT зеркален LEFT в PNG. Первые кадры idle DOWN и LEFT совпадают с концептом. Позы получены пиксельной перерисовкой и перемещением отдельных областей; TOP и финальная смерть дорисованы. FPS не задаёт частоту урона. Проверка статическая, LibGDX не запускался.
