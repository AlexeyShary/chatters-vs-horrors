# Implementation Plan: 02 — подготовка проекта и SDD

Ветка `feature/02-project-prepare` · [Принятая спецификация](spec.md)

## Summary

Проверить выбор каталога Spec Kit, изолировать генерацию списка ресурсов от исходников,
подключить тесты обоих модулей и воспроизвести успешный и аварийный сценарии.

## Technical Context

Windows, PowerShell, JDK 21, Wrapper 9.9.4, LibGDX 1.14.2, JUnit Jupiter 5.12.2.
Работа без окна, IDE и сетевых игровых сервисов. Зависимости доступны из кеша или Maven Central.

## Constitution Check

I — только инфраструктура этапа 02. II–III — без графического контекста и изменений симуляции.
IV — assets остаётся источником данных, производный индекс пишется в build.
V — JUnit проверяет запуск без графики и состав индекса. После проектирования исключений нет.

## Project Structure

### Documentation (this feature)

[Решения](research.md), [данные](data-model.md), [контракт](contracts/build.md),
[проверка](quickstart.md) и [задачи](tasks.md).

### Source Code (repository root)

build.gradle настраивает тестовые зависимости. lwjgl3/build.gradle формирует индекс.
Тесты в core/src/test/java и lwjgl3/src/test/java. Правила разработки в AGENTS.md.

## Complexity Tracking

Новых модулей и изменений игрового кода нет.
