# Veilbound (Связанный завесой) — WARLOCK v01

Статус: готово к художественной приёмке. Утверждённый статичный концепт №1: Veilbound.

## Интеграция

Распаковать в корень проекта. Комплект: `assets/sprites/characters/warlock/`; размер кадра 18×24, опора bottom-center, RGBA, nearest-neighbor. Порядок строк DOWN → LEFT → RIGHT → TOP, RIGHT — зеркальный LEFT, одно направление = DOWN. Без полей и зазоров. FPS из `animations.json`.

| Ключ | Направлений | Кадров/напр. | FPS | PNG |
|---|---:|---:|---:|---|
| [idle](../../assets/sprites/characters/warlock/idle.png) | 4 | 2 | 2 | 36×96 |
| [walk](../../assets/sprites/characters/warlock/walk.png) | 4 | 4 | 7 | 72×96 |
| [attack](../../assets/sprites/characters/warlock/attack.png) | 4 | 4 | 5 | 72×96 |
| [fish](../../assets/sprites/characters/warlock/fish.png) | 4 | 4 | 4 | 72×96 |
| [death](../../assets/sprites/characters/warlock/death.png) | 1 | 4 | 5 | 72×24 |
| [drink](../../assets/sprites/characters/warlock/drink.png) | 1 | 4 | 3 | 72×24 |
| [seeking](../../assets/sprites/characters/warlock/seeking.png) | 1 | 4 | 3 | 72×24 |
| [celebrating](../../assets/sprites/characters/warlock/celebrating.png) | 1 | 4 | 6 | 72×24 |

72 кадра, 8 PNG + [manifest](../../assets/sprites/characters/warlock/animations.json). Все анимации цикличны, кроме death (удержание последнего кадра); действующие правила ART_SPEC 0.8 остаются. Атака не определяет момент нанесения урона.

- [Лист кадров](warlock-v01-preview.png)
- [GIF](warlock-v01-animation-preview.gif)
- [Ракурсы и сравнение классов](warlock-archer-v01-directions.png)
- [Превью карты](warlock-archer-v01-map-preview.png)

Новый ID `WARLOCK` и `sprite_set=sprites/characters/warlock` предлагаются для интеграции. Не добавлялись в classes.csv: характеристики и веса генерации новых классов пока не согласованы, нужна актуальная версия проекта. Не изменять существующие ID и снимки классов.

Первые кадры idle DOWN/LEFT попиксельно сохраняют утверждённые концепты. Спина, промежуточные позы, FPS — художественные решения производства. Превью карты — статический композит, GIF — дискретизация 20 FPS, не рендер LibGDX. Отдельных снарядов и VFX нет. Проверка в движке не проводилась.
