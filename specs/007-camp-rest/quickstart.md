# Проверка этапа 08

В корне проекта с JDK 21 выполнить в PowerShell

~~~powershell
.\gradlew.bat --version
.\gradlew.bat :core:classes :lwjgl3:classes
.\gradlew.bat test
.\gradlew.bat :core:headless --args="--camp RU"
.\gradlew.bat :lwjgl3:verifyEvents --args="RU --camp"
.\gradlew.bat :lwjgl3:verifyEvents --args="EN --camp"
.\gradlew.bat :lwjgl3:run --args="--camp RU"
.\gradlew.bat :lwjgl3:run --args="--camp EN 130"
~~~

В окне 1600×900 проследить за 30 героями, ростом HP в лагере, ориентацией и выходом
к новым целям. При тревоге на тике 130 движение и восстановление прекращаются.
В обычном прогоне дождаться повторного возвращения выживших после мирной активности.
См. [условия запуска](contracts/camp.md) и [критерии](spec.md).

## Результаты 31.12.2026

JDK 21.0.2, Gradle 9.9.4. Сборка обоих модулей успешна. В отчётах
core/build/reports/tests/test/index.html и lwjgl3/build/reports/tests/test/index.html
прошли соответственно 49 и 1 тест, без пропусков. Семь новых проверок CampTest
охватывают расчёт HP, замену срока в CSV, занятые места, гибель, тревогу,
повторный выбор и воспроизводимость.

Два повтора без окна и сверка окна с эталоном RU и EN прошли по 2600 тиков с seed 42.
Команда verifyEvents сохраняет кадры в lwjgl3/build/event-replay под именами
camp-RU- и camp-EN- с отметками arrival, healing, departure, return.
При семи и более отдыхающих полные подписи размещаются по сторонам лагеря.
Номера над героями соответствуют номерам в демонстрационных именах. При одновременном
выходе обычные подписи могут пересекаться. Ручная приёмка владельцем впереди.
