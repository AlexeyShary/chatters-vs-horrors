# Этап 03 — план реализации

[Спецификация](spec.md) · feature/03-map-loader

## Summary

Прочитать внешний комплект в упорядоченный список размещений. Для каждого кадра выбрать
область текстуры по времени и вывести её один раз через SpriteBatch в FitViewport.

## Technical Context

Java 21, LibGDX 1.14.2, desktop LWJGL3, JUnit 5. Конечная ортогональная карта,
слои CSV, внешние атласы TSX, нижняя центральная опора объектов. Без дополнительных библиотек.

## Constitution Check

I — только карта и окно. II–III — модель не зависит от окна и не содержит игровой логики.
IV — относительные внешние пути, исходники только для чтения. V — JUnit и визуальная проверка
по [инструкции](quickstart.md). После проектирования отклонений нет.

## Project Structure

core/src/main/java — WorldMap, WorldLoader и Main. lwjgl3/src/main/java — параметры окна.
core/src/test/java — тесты данных и геометрии. [Решения](research.md), [модель](data-model.md),
[контракт](contracts/map.md), [задачи](tasks.md).
