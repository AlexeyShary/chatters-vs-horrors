# Грибной дед — Old Amanita v01

ID (предложение): `MUSHROOM_ELDER`. Принятый концепт: `mushroom-elder-01-old-amanita`.

Путь `sprites/monsters/mushroom_elder` относительно `assets/`. Размер кадра 22×28, 44 кадра.

| key | frames/dir | directions | FPS | PNG |
|---|---:|---:|---:|---|
| idle | 2 | 4 | 2 | 44×112 |
| walk | 4 | 4 | 4 | 88×112 |
| attack | 4 | 4 | 6 | 88×112 |
| death | 4 | 1 | 4 | 88×28 |

[Manifest](../../assets/sprites/monsters/mushroom_elder/animations.json) · [Лист](./mushroom-elder-v01-preview.png) · [GIF](./mushroom-elder-v01-animation-preview.gif).

Порядок DOWN, LEFT, RIGHT, TOP; death — DOWN, один проход и удержание последнего кадра. Опора — центр нижней границы кадра, RGBA, nearest-neighbor. RIGHT зеркален LEFT в PNG. Первые кадры idle DOWN и LEFT совпадают с концептом. Позы получены пиксельной перерисовкой и перемещением отдельных областей; TOP и финальная смерть дорисованы. FPS не задаёт частоту урона. Проверка статическая, LibGDX не запускался.
