# Implementation Plan — 07. Событийный слой и журнал

Ветка feature/07-event-layer · 31.12.2026 · [Требования](spec.md)

## Summary

Расширить Demo отдельным режимом с реальными маршрутами, контрольными исходами
и одним проходом до ухода на отдых. Публиковать подписанные снимки и факты для показа.

## Technical Context

Windows, Java 21, Gradle Wrapper, LibGDX 1.14.2, LWJGL3, JUnit 5. Внешние CSV и PNG.
До 30 героев, шаг 100 мс, 500 записей. Сверка по [инструкции](quickstart.md).

## Constitution Check

До и после проектирования соблюдены I–V. Дальнейшие механики заменены контрольными
исходами. Единый Demo.tick, стабильный порядок героев и отдельный seeded RNG,
внешние каталоги, автоматические проверки без GPU и ручная проверка слоя отображения.

## Project Structure

В core пакет events содержит каталог, попытку, журнал. navigation связывает попытки
с движением, Main и Overlay показывают снимки. Тесты зеркально в core/src/test.
[Решения](research.md), [модель](data-model.md), [контракт](contracts/demo.md).

## Complexity Tracking

Отклонений нет.
