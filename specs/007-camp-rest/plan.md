# Implementation Plan — 08. Лагерь и отдых

Ветка feature/08-camp-rest · 31.12.2026 · [Требования](spec.md)

## Summary

После TO_CAMP освободить цель, со следующего тика искать REST. При прибытии
сохранить исходное здоровье и срок. Завершив лечение, освободить место и вернуться
к выбору на следующем тике. Отдельная демонстрация начинается с 30 раненых героев.

## Technical Context

Windows, Java 21, Gradle Wrapper, LibGDX 1.14.2, LWJGL3, JUnit 5. Шаг 100 мс.
Штатная карта и activities.csv. Команды проверки приведены в [quickstart](quickstart.md).

## Constitution Check

I–V до и после проектирования соблюдены. Без новых боевых правил, общий Demo.tick
для окна и повторов, фиксированный seed и порядок, внешний срок, проверки JUnit и кадры.

## Project Structure

В core расчёт периода отдыха в events, маршруты и резервы в navigation, запуск через
Main и Diagnostics. В lwjgl3 тестовый EventReplay сверяет снимки. [Решения](research.md),
[данные](data-model.md), [запуск](contracts/camp.md).

## Complexity Tracking

Отклонений нет.
