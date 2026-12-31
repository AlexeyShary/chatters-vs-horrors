# Этап 07

Пути исходников относительно core/src/main/java/io/github/alexsh/chattersvshorrors,
тесты в том же пакете core/src/test/java. Порядок фаз последовательный.

## Подготовка
- [x] T001 Проверить входы core/build.gradle и переиспользовать characters/SpriteContract.java.
## Основа
- [x] T002 Проверить каталоги и шаблоны в events/EventData.java (FR-001,006,009).
## US1 P1 — минимальная поставка
- [x] T003 [US1] Проверить сроки и выбор в events/EventTest.java и реализовать events/Attempt.java (FR-002–004).
- [x] T004 [US1] Связать исходы и резервы в navigation/EventRun.java, navigation/Navigation.java и navigation/Demo.java (FR-003–005).
## US2 P1
- [x] T005 [US2] Проверить историю в events/EventTest.java и реализовать events/Journal.java (FR-005–007).
- [x] T006 [US2] Подключить Overlay.java и Main.java для подписей и журнала (FR-007–008).
## US3 P2
- [x] T007 [US3] Реализовать показ VFX в Overlay.java и проверки в events/EventTest.java (FR-009–010).
## Проверка
- [x] T008 Проверить повторы в navigation/EventRunTest.java (FR-011), сборку и отчёт, обновить specs/006-event-layer/quickstart.md и docs/ROADMAP.md.

US1 проверяется без окна по SC-001–002, US2 через SC-003–004, US3 через SC-004–005.
Можно параллельно готовить примеры CSV и визуальные сценарии.
