# Лесной скуф — Forest Slob v01

Концепт 01, кадр 24×28 px, 44 кадра.

Игровой комплект: [`assets/sprites/monsters/forest_skuf/`](../../assets/sprites/monsters/forest_skuf/).

| Анимация | Направлений | Кадров/напр. | FPS | PNG |
|---|---:|---:|---:|---|
| idle | 4 | 2 | 2 | 48×112 |
| walk | 4 | 4 | 4 | 96×112 |
| attack | 4 | 4 | 6 | 96×112 |
| death | 1 | 4 | 5 | 96×28 |

DOWN → LEFT → RIGHT → TOP, bottom-center, nearest, прозрачный RGBA, без промежутков. Death — DOWN, однократно, последний кадр удерживается согласно игровой логике. RIGHT зеркален LEFT. Первые кадры idle DOWN и LEFT взяты из принятого концепта без изменений.

[Лист кадров](forest-skuf-v01-preview.png) · [GIF](forest-skuf-v01-animation-preview.gif).

CSV и баланс не изменены. Проверка в LibGDX не выполнялась.
