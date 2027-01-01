# Подозрительный куст — Berry Mimic v01

ID (предложение): `SUSPICIOUS_BUSH`. Принятый концепт: `suspicious-bush-02-berry-mimic`.

Путь `sprites/monsters/suspicious_bush` относительно `assets/`. Размер кадра 24×24, 44 кадра.

| key | frames/dir | directions | FPS | PNG |
|---|---:|---:|---:|---|
| idle | 2 | 4 | 2 | 48×96 |
| walk | 4 | 4 | 5 | 96×96 |
| attack | 4 | 4 | 7 | 96×96 |
| death | 4 | 1 | 4 | 96×24 |

[Manifest](../../assets/sprites/monsters/suspicious_bush/animations.json) · [Лист](./suspicious-bush-v01-preview.png) · [GIF](./suspicious-bush-v01-animation-preview.gif).

Порядок DOWN, LEFT, RIGHT, TOP; death — DOWN, один проход и удержание последнего кадра. Опора — центр нижней границы кадра, RGBA, nearest-neighbor. RIGHT зеркален LEFT в PNG. Первые кадры idle DOWN и LEFT совпадают с концептом. Позы получены пиксельной перерисовкой и перемещением отдельных областей; TOP и финальная смерть дорисованы. FPS не задаёт частоту урона. Проверка статическая, LibGDX не запускался.
