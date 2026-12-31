# Implementation Plan — 10. Боевое ядро и лес

Ветка feature/10-battle · 31.12.2026 · [Требования](spec.md)

## Summary

Подключить охоту к общему циклу, выделить правила ударов и бой на карте.
Передавать в снимке монстров, атаки и попадания. Центрировать три строки подписи.

## Technical Context

Windows, Java 21, Gradle Wrapper, LibGDX 1.14.2, LWJGL3, JUnit 5. Шаг 100 мс.
Карта, CSV, комплекты из assets и config/settings.json. Команды в [quickstart](quickstart.md).

## Constitution Check

I–V до и после проектирования соблюдены. Без нового PvP и выдачи порч. Единый
Demo.tick, отдельные случайные потоки, параметры из данных, проверки JUnit и кадры.

## Project Structure

В core пакеты events и navigation для правил и положения бойцов. FighterView
и Overlay показывают снимки. В lwjgl3 EventReplay сверяет результаты.
[Решения](research.md), [данные](data-model.md), [запуск](contracts/hunt.md).

## Complexity Tracking

Отклонений нет.
