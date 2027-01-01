# Улитка смерти — Doom Spiral v01

Концепт 02, кадр 24×20 px, 44 кадра.

Игровой комплект: [`assets/sprites/monsters/death_snail/`](../../assets/sprites/monsters/death_snail/).

| Анимация | Направлений | Кадров/напр. | FPS | PNG |
|---|---:|---:|---:|---|
| idle | 4 | 2 | 2 | 48×80 |
| walk | 4 | 4 | 3 | 96×80 |
| attack | 4 | 4 | 6 | 96×80 |
| death | 1 | 4 | 4 | 96×20 |

DOWN → LEFT → RIGHT → TOP, bottom-center, nearest, прозрачный RGBA, без промежутков. Death — DOWN, однократно, последний кадр удерживается согласно игровой логике. RIGHT зеркален LEFT. Первые кадры idle DOWN и LEFT взяты из принятого концепта без изменений.

[Лист кадров](death-snail-v01-preview.png) · [GIF](death-snail-v01-animation-preview.gif).

CSV и баланс не изменены. Проверка в LibGDX не выполнялась.
