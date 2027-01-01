# Боевой пельмень — Iron Pelmen v01

Концепт 01, кадр 20×20 px, 44 кадра.

Игровой комплект: [`assets/sprites/monsters/battle_dumpling/`](../../assets/sprites/monsters/battle_dumpling/).

| Анимация | Направлений | Кадров/напр. | FPS | PNG |
|---|---:|---:|---:|---|
| idle | 4 | 2 | 3 | 40×80 |
| walk | 4 | 4 | 8 | 80×80 |
| attack | 4 | 4 | 10 | 80×80 |
| death | 1 | 4 | 5 | 80×20 |

DOWN → LEFT → RIGHT → TOP, bottom-center, nearest, прозрачный RGBA, без промежутков. Death — DOWN, однократно, последний кадр удерживается согласно игровой логике. RIGHT зеркален LEFT. Первые кадры idle DOWN и LEFT взяты из принятого концепта без изменений.

[Лист кадров](battle-dumpling-v01-preview.png) · [GIF](battle-dumpling-v01-animation-preview.gif).

CSV и баланс не изменены. Проверка в LibGDX не выполнялась.
