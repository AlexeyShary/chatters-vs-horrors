# Демонический бобр — Bone Chopper v01

Концепт 04, кадр 24×24 px, 44 кадра.

Игровой комплект: [`assets/sprites/monsters/demonic_beaver/`](../../assets/sprites/monsters/demonic_beaver/).

| Анимация | Направлений | Кадров/напр. | FPS | PNG |
|---|---:|---:|---:|---|
| idle | 4 | 2 | 2 | 48×96 |
| walk | 4 | 4 | 7 | 96×96 |
| attack | 4 | 4 | 9 | 96×96 |
| death | 1 | 4 | 5 | 96×24 |

DOWN → LEFT → RIGHT → TOP, bottom-center, nearest, прозрачный RGBA, без промежутков. Death — DOWN, однократно, последний кадр удерживается согласно игровой логике. RIGHT зеркален LEFT. Первые кадры idle DOWN и LEFT взяты из принятого концепта без изменений.

[Лист кадров](demonic-beaver-v01-preview.png) · [GIF](demonic-beaver-v01-animation-preview.gif).

CSV и баланс не изменены. Проверка в LibGDX не выполнялась.
