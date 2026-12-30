# Этап 05 — персонажи и навигация

[Спецификация](spec.md) · feature/05-persons-and-navigation

## Summary

Загрузить технические слои отдельно от текстур. Применить A* на сетке карты.
Единый обработчик тиков обслуживает демонстрацию в окне и контрольный прогон без окна.
Клиент объединяет героев и декорации по высоте опоры.

## Technical Context

JDK 21, геометрия java.awt.geom без дисплея, LibGDX, JUnit 5. Позиции в исходных пикселях.

## Constitution Check

I — только демонстрация движения. II–III — состояние меняет один поток на тиках ядра.
IV — внешний TMX, CSV и манифест Fighter. V — тесты геометрии, маршрутов и сравнение с окном.
Отклонений нет.

## Project Structure

core/src/main/java/io/github/alexsh/chattersvshorrors — пакет navigation, FighterView,
интеграция Main и simulation. Тесты в core/src/test/java.
[Модель](data-model.md), [решения](research.md), [запуск](contracts/demo.md),
[проверка](quickstart.md), [задачи](tasks.md).
