# Trailwarden (Хранитель троп) — ARCHER v01

Статус: готово к художественной приёмке. Утверждённый статичный концепт №1: Trailwarden.

## Интеграция

Распаковать в корень проекта. Комплект: `assets/sprites/characters/archer/`; размер кадра 18×24, опора bottom-center, RGBA, nearest-neighbor. Порядок строк DOWN → LEFT → RIGHT → TOP, RIGHT — зеркальный LEFT, одно направление = DOWN. Без полей и зазоров. FPS из `animations.json`.

| Ключ | Направлений | Кадров/напр. | FPS | PNG |
|---|---:|---:|---:|---|
| [idle](../../assets/sprites/characters/archer/idle.png) | 4 | 2 | 2 | 36×96 |
| [walk](../../assets/sprites/characters/archer/walk.png) | 4 | 4 | 8 | 72×96 |
| [attack](../../assets/sprites/characters/archer/attack.png) | 4 | 4 | 8 | 72×96 |
| [fish](../../assets/sprites/characters/archer/fish.png) | 4 | 4 | 4 | 72×96 |
| [death](../../assets/sprites/characters/archer/death.png) | 1 | 4 | 5 | 72×24 |
| [drink](../../assets/sprites/characters/archer/drink.png) | 1 | 4 | 3 | 72×24 |
| [seeking](../../assets/sprites/characters/archer/seeking.png) | 1 | 4 | 4 | 72×24 |
| [celebrating](../../assets/sprites/characters/archer/celebrating.png) | 1 | 4 | 6 | 72×24 |

72 кадра, 8 PNG + [manifest](../../assets/sprites/characters/archer/animations.json). Все анимации цикличны, кроме death (удержание последнего кадра); действующие правила ART_SPEC 0.8 остаются. Атака не определяет момент нанесения урона.

- [Лист кадров](archer-v01-preview.png)
- [GIF](archer-v01-animation-preview.gif)
- [Ракурсы и сравнение классов](warlock-archer-v01-directions.png)
- [Превью карты](warlock-archer-v01-map-preview.png)

Новый ID `ARCHER` и `sprite_set=sprites/characters/archer` предлагаются для интеграции. Не добавлялись в classes.csv: характеристики и веса генерации новых классов пока не согласованы, нужна актуальная версия проекта. Не изменять существующие ID и снимки классов.

Первые кадры idle DOWN/LEFT попиксельно сохраняют утверждённые концепты. Спина, промежуточные позы, FPS — художественные решения производства. Превью карты — статический композит, GIF — дискретизация 20 FPS, не рендер LibGDX. Отдельных снарядов и VFX нет. Проверка в движке не проводилась.
