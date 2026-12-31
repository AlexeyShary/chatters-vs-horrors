# Этап 09

Пути относительно core/src/main/java/io/github/alexsh/chattersvshorrors.
Для тестов использовать соответствующий пакет в core/src/test/java.

## Подготовка
- [x] T001 Проверить входные таблицы и комплект в assets/data и assets/sprites/characters/fighter.
## Основа
- [x] T002 Прочитать сроки в events/EventData.java, обновить events/EventTest.java, navigation/CampTest.java и navigation/EventRunTest.java (FR-006).
## US1 P1
- [x] T003 [US1] Подключить режим в navigation/Demo.java, navigation/EventRun.java и simulation/Diagnostics.java (FR-001–002).
- [x] T004 [US1] Проверить ориентацию и веса в navigation/FishingTest.java (SC-001).
## US2 P1
- [x] T005 [US2] Применить срок в events/Attempt.java, переключить клипы в FighterView.java и проверить награды в navigation/FishingTest.java (FR-003–004).
## US3 P1
- [x] T006 [US3] Отделить тела в navigation/EventRun.java и navigation/Demo.java, обновить Main.java и FighterView.java (FR-005–006).
- [x] T007 [US3] Проверить смерть, отмену и повторы в navigation/FishingTest.java (FR-005–007).
## Проверка
- [x] T008 Сверить окно в lwjgl3/src/test/java/io/github/alexsh/chattersvshorrors/lwjgl3/EventReplay.java, обновить specs/008-fishing/quickstart.md и docs/ROADMAP.md (SC-004–005).

Сначала данные и выбор, затем обе реакции. Проверки наград и смерти независимы.
