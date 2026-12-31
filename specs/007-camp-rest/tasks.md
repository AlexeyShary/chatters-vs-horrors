# Этап 08

Пути относительно core/src/main/java/io/github/alexsh/chattersvshorrors.
Для тестов использовать тот же пакет в core/src/test/java.

## Подготовка
- [x] T001 Проверить загрузку REST в events/EventData.java и резервы navigation/Demo.java.
## Основа
- [x] T002 Добавить режим --camp в Main.java, simulation/Diagnostics.java и navigation/Demo.java.
## US1 P1
- [x] T003 [US1] Обработать TO_CAMP, путь и резервы в navigation/EventRun.java и navigation/Demo.java (FR-001–003).
- [x] T004 [US1] Проверить карту, конкуренцию и освобождение в navigation/CampTest.java (SC-001).
## US2 P1
- [x] T005 [US2] Реализовать лечение в events/Rest.java и отмену в navigation/EventRun.java (FR-003–005).
- [x] T006 [US2] Проверить арифметику, CSV и тревогу в navigation/CampTest.java (SC-002–003).
## US3 P1
- [x] T007 [US3] Замкнуть цикл в navigation/Demo.java и navigation/EventRun.java, проверить повторы в navigation/CampTest.java (FR-006–007).
## Проверка
- [x] T008 Сверить окно в lwjgl3/src/test/java/io/github/alexsh/chattersvshorrors/lwjgl3/EventReplay.java и зафиксировать результаты в specs/007-camp-rest/quickstart.md и docs/ROADMAP.md (SC-004–005).

Сначала подготовить режим и переход, затем лечение и повторный выбор.
Проверки арифметики независимы от визуальной проверки.
