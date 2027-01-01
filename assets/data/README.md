# Игровые данные — 0.7

Контракты: [GDD](../../docs/GDD.md), [ART_SPEC](../../docs/ART_SPEC.md). CSV — источник контента и баланса, GDD — правил. Все значения здесь стартовые для тестирования, не итоговый баланс.

## Формат и валидация

- UTF-8, запятая, десятичная точка, английские заголовки; ID uppercase, уникальны в каталоге; ссылки через ID. Пути регистрозависимы, относительно `assets/`. `notes` игнорируется движком. Стандартное CSV-экранирование кавычек, запятых и переносов.
- Поля обязательны, кроме явно необязательных ниже; пустая ячейка не равна нулю. `name_en` может быть пустым (fallback RU). Целые HP/XP/урон/защита/уворот; коэффициенты и веса конечные, неотрицательные; HP и атака положительные; max_attack ≥ min_attack. Веса могут быть дробными; ноль отключает запись. Каждый полный пул выбора должен иметь положительную сумму весов. Для каталога атак проверять отдельно каждого босса. В динамике фильтровать доступность перед выбором; нулевая доступная сумма означает повтор ожидания/завершение активности.
- Времена симуляции кратны 0,1 с; длительности и интервалы положительны, min ≤ max; offsets VFX могут быть отрицательными. Указанные ссылки и файлы валидировать; ошибка запуска с английским file/row/field. Исключения по карте и старым сейвам — GDD. Headless не декодирует изображения; использует те же правила и валидные fixtures. На промежуточных этапах проверяются каталоги реализованных механик.
- Изменения после перезапуска, внешние assets, без версионирования. Персональные снимки: класс, характер, базовые статы, кривая XP, полученные порчи; глобальные параметры и новые порчи актуальны. Save отдельно.

## Каталоги и поля

| Файл | Семантика |
|---|---|
| `simulation.csv` | `id,value,notes`: все перечисленные глобальные параметры обязательны; MOVE_SPEED_PIXELS_PER_SECOND — исходные px/с; времена в секундах; BOSS_DODGE_REACTION_PERCENT 0–100; MONSTER_SPAWN_DISTANCE_PIXELS — исходные px. |
| `base_stats.csv` | `stat_id,value,notes`: MAX_HP, ATTACK, DEFENSE, DODGE_CHANCE — числовые основы; LEVEL=1, XP=0; CURRENT_HP=`max_hp`, MIN_ATTACK/MAX_ATTACK пусты (производные), ATTACK_RANGE справочно (`1/4`), не парсить как число. |
| `classes.csv` | id, name/name_en, `*_multiplier`, `*_per_level` относительно базы, min/max_attack_percent (целые %, 0 < min ≤ max), attack_range в тайлах (10 px), sprite_set — директория комплекта с animations.json, generation_weight. Формула base × (multiplier + per_level × (level−1)), порчи, округление; §6 GDD. |
| `personalities.csv` | id, name/name_en, hunting/fishing/drinking_weight; generation_weight. Лечение не входит в выбор. |
| `experience.csv` | level, required_xp; уровень 1 = 0 XP неявно; строки с уровня 2 подряд, строго возрастающие накопительные целые пороги. После последней строки продолжить последним положительным шагом; если только одна строка, шаг от 0 XP. |
| `activities.csv` | id, name/name_en, zone (описание), duration_seconds после прибытия; event_interval_min_seconds/max_seconds — случайное ожидание. ID HUNT/FISH/DRINK/REST; для REST интервалы пусты, XP нет, отдельной таблицы событий нет. |
| `monsters.csv` | id, name/name_en, hp, min/max_attack, defense, dodge_chance, attack_range в тайлах, attack_interval_seconds, xp, spawn_weight, sprite_set. XP за победу только отсюда. Dodge монстра <100 для исключения неуязвимости. |
| `bosses.csv` | id, name/name_en, hp_base, hp_per_player (целые, итог HP при N≥1 положителен), defense, dodge_chance (0–99), spawn_weight, xp, sprite_set. Урон только из boss_attacks.csv, прежний дублирующий damage удалён. |
| `boss_attacks.csv` | id, boss_id, area_shape=CIRCLE, target_mode=BOSS_CENTER/RANDOM_PLAYER/RANDOM_PLAYERS, target_count (1 для первых двух, положительное для третьего), area_size — радиус в исходных px, warning_seconds, damage (целый положительный), interval_seconds (пауза после удара), weight, vfx_id (необязательный). |
| `corruption.csv` | id, name/name_en, hp/attack/defense/dodge_multiplier (неотрицательные, hp/attack положительные), notes. 1 = без изменения. Равный шанс ещё не полученных ID; снимок полученной порчи. |
| `effects.csv` | id, sprite_sheet (PNG), frames (целое >0), fps (>0), offset_x/y (исходные px, +Y вверх), notes. Горизонтальная строка кадров, размер выводится из PNG, anchor bottom-center. Одноразовый VFX, §4.1 ART_SPEC. |

## События

Поля всех трёх файлов: `id,event_type,weight,xp,vfx_id,log_template,log_template_en,notes`. RU и EN шаблоны, поддерживаемые подстановки `{hero}`, `{other}`, `{xp}`. `other` только для парных/боевых событий, `xp` только если начисляется в данном сообщении; `hero` — инициатор (результат боя — победитель). Начало PvE/PvP и общий локализованный результат — отдельные строки. Неизвестный placeholder — ошибка валидации. Необязательный vfx_id ссылается на effects.csv; пустой — штатная реакция.

- HUNT: XP, PVE, INSTANT_DEATH. FISH: XP, INSTANT_DEATH. DRINK: XP, SOCIAL_XP, PVP.
- XP/SOCIAL_XP/PVP: обязательный целый XP ≥0 каждому выжившему участнику. PVE/INSTANT_DEATH: XP пустой. PvE награда из монстра. Прерванное событие не награждается, ранее начисленный XP не откатывается.
- SOCIAL_XP: любой другой живой в TAVERN, независимо от его состояния; PvP: другой DRINKING и свободная достижимая пара. Недоступные записи исключаются до случайного выбора.
- CELEBRATING = 4 с, труп игрока = 30 с, монстра = 2 с (simulation.csv); VFX независим от таймеров.

## Готовность данных

Набор ресурсов произведён. В [classes.csv](classes.csv) четыре уникальных комплекта (каждый 18×24, 72 кадра, 8 PNG + manifest):

| ID | sprite_set | Комплект |
|---|---|---|
| `FIGHTER` | [`sprites/characters/fighter`](../sprites/characters/fighter/animations.json) | Fighter v02 |
| `BERSERK` | [`sprites/characters/berserk`](../sprites/characters/berserk/animations.json) | Horned Reaver v01 |
| `MAGE` | [`sprites/characters/mage`](../sprites/characters/mage/animations.json) | Ember Scholar v01 |
| `THEIF` | [`sprites/characters/thief`](../sprites/characters/thief/animations.json) | Mossblade v01 |

При создании новых персонажей используется актуальный `sprite_set` из `classes.csv`. Уже созданные персонажи и старые сохранения сохраняют путь из собственного снимка класса (GDD §6.3, §12); автоматическая миграция снимков не вводится. Комплект fighter остаётся доступным.

`GHOUL` — Могильный гуль / Grave Ghoul, `sprites/monsters/ghoul` (18×24, 44 кадра); бывший ZOMBIE переименован; старый каталог zombie в исходном архиве — неиспользуемый текущим CSV дубликат ghoul, не часть активного реестра. `HORROR` — Безликий / The Hollow One, `sprites/bosses/horror` (50×60, 12 кадров), технический ID и ссылки boss_attacks.csv сохранены. Размер кадра и FPS берутся из `animations.json` каждого комплекта. Нет глобального размера для монстров/боссов.

| VFX | Кадр | frames | fps | offset_x | offset_y | Использование |
|---|---|---:|---:|---:|---:|---|
| CTHULHU_TENTACLES | 48×44 | 8 | 6 | 0 | -9 | CTHULHU_DEATH, TENTACLE_RAIN |
| GOLDEN_SPARKLES | 36×36 | 4 | 6 | 0 | -5 | GPU_5090 |
| WASP_SWARM | 40×38 | 8 | 8 | 0 | -5 | WASP_DEATH |

CSV уже обновлены непосредственно: в этой редакции изменены только три поля sprite_set в classes.csv; предыдущие VFX и остальные CSV сохранены. Старый `docs/art/vfx-v01-data.patch` не применять (история производства). Все ссылки проверены статически, см. [CONTENT_AUDIT](../../docs/CONTENT_AUDIT.md). Реальная fail-fast валидация, загрузка, рендер и headless fixtures — задачи реализации, не подтверждены этим аудитом.

Числовые коэффициенты и ID владельца (включая THEIF) сохранены, кроме намеренного переименования ZOMBIE → GHOUL; баланс не изменён. Вес мгновенной смерти при рыбалке 1/13, при охоте 1/14 при доступном PvE: высокий риск, не исправлять до полноценной балансировки на 16. Отступ спавна монстра 20 px сохранён; все 11 позиций статически доступны, проверить на 10.

### Размер отряда и сложность босса
В simulation.csv поле BOSS_HP_PERCENT содержит шесть целых процентов от 1 до 100 через / в неубывающем порядке для 5, 10, 15, 20, 25, 30 героев. Промежуточные значения интерполируются. Если строки нет, используется 100%. При 1–4 героях HP рассчитывается как для пяти. BOSS_SMALL_PARTY_DAMAGE — целый положительный множитель урона для 1–4 героев, при отсутствии равен 1. Оба значения фиксируются на старте боя.
BOSS_HP_SPREAD_PERCENT задаёт симметричный разброс HP после расчёта по числу героев. Целое от 0 до 99. При 25 каждый целый процент от 75 до 125 равновероятен. Ноль или отсутствие строки отключают разброс. Урон и частота атак от этой настройки не зависят.
