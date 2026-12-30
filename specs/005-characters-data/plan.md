# Этап 06 — план реализации

[Спецификация](spec.md) · feature/06-characters-data

## Summary

Один каталог загружается до создания героев. Персональный снимок задаёт параметры
роста и предпочтения. Выбор доступной активности предшествует резервированию места.
Для графики используется комплект выбранного класса.

## Technical Context

JDK 21, JUnit 5, LibGDX. Контент UTF-8. Десятичные значения характеристик и весов
сохраняются точно. Режим без окна не создаёт текстуры.

## Constitution Check

I — нет наград за демонстрацию, боя и записи на диск. II–III — один расчёт и RNG симуляции.
IV — внешний контент и диагностика. V — тесты данных, изменения каталога и сравнение запусков.
Исключений нет.

## Project Structure

core/src/main/java/io/github/alexsh/chattersvshorrors — пакет characters,
navigation/Demo и Navigation, Main и FighterView. Тесты в core/src/test/java.
[Модель](data-model.md), [решения](research.md), [контракт](contracts/characters.md),
[проверка](quickstart.md), [задачи](tasks.md).
