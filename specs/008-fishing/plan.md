# Implementation Plan — 09. Рыбалка

Ветка feature/09-fishing · 31.12.2026 · [Требования](spec.md)

## Summary

Использовать существующие попытки и лагерь. Сроки реакции и показа тела читать
из simulation.csv. Передавать в кадр отдельный список тел. Подключить три клипа
из комплекта героя и контрольный режим --fishing.

## Technical Context

Windows, Java 21, Gradle Wrapper, LibGDX 1.14.2, LWJGL3, JUnit 5. Шаг 100 мс.
Карта, CSV и комплекты из assets. Проверки в [quickstart](quickstart.md).

## Constitution Check

I–V соблюдены до и после проектирования. Рыбалка без будущих механик, общий
Demo.tick, воспроизводимые повторы, внешние сроки и клипы, тесты без GPU и контрольные кадры.

## Project Structure

В core пакеты events и navigation отвечают за исходы, FighterView за графику.
В lwjgl3 тестовый EventReplay сверяет снимки. [Решения](research.md),
[данные](data-model.md), [запуск](contracts/fishing.md).

## Complexity Tracking

Отклонений нет.
