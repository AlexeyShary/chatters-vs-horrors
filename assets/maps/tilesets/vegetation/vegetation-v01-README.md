# Vegetation v0.1

Новые ресурсы, существующие файлы не заменяются.
- trees.tsx: 40×50 px, OAK_DARK ID 0, OAK_GOLD ID 4, PINE ID 8.
- bushes.tsx: 24×20 px, BUSH_GREEN ID 0, BUSH_BERRIES ID 4, BUSH_FLOWERS ID 8.
- Только первый столбец каждого набора — анимированные объекты для размещения; остальные столбцы — служебные кадры.
- YSort, objectalignment=bottom (bottom-center), масштаб 100%, rotation 0.
- Collisions: отдельные прямоугольники вокруг основания, а не всей кроны. Начальный ориентир для дерева 8×5 px, для куста 12×5 px; уточнять по месту и сетке A*.
- Не запекать в Ground или Decoration. Проверить анимацию, якорь и порядок отрисовки в Tiled/LibGDX.
