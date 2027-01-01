# Некрохомяк — Bone Cheeks v01

ID (предложение): `NECRO_HAMSTER`. Принятый концепт: `necro-hamster-01-bone-cheeks`.

Путь `sprites/monsters/necro_hamster` относительно `assets/`. Размер кадра 20×18, 44 кадра.

| key | frames/dir | directions | FPS | PNG |
|---|---:|---:|---:|---|
| idle | 2 | 4 | 3 | 40×72 |
| walk | 4 | 4 | 10 | 80×72 |
| attack | 4 | 4 | 9 | 80×72 |
| death | 4 | 1 | 6 | 80×18 |

[Manifest](../../assets/sprites/monsters/necro_hamster/animations.json) · [Лист](./necro-hamster-v01-preview.png) · [GIF](./necro-hamster-v01-animation-preview.gif).

Порядок DOWN, LEFT, RIGHT, TOP; death — DOWN, один проход и удержание последнего кадра. Опора — центр нижней границы кадра, RGBA, nearest-neighbor. RIGHT зеркален LEFT в PNG. Первые кадры idle DOWN и LEFT совпадают с концептом. Позы получены пиксельной перерисовкой и перемещением отдельных областей; TOP и финальная смерть дорисованы. FPS не задаёт частоту урона. Проверка статическая, LibGDX не запускался.
