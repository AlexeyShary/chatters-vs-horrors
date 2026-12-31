# Проверка этапа 12
В PowerShell из корня на JDK 21 выполнить
~~~powershell
.\gradlew.bat --version
.\gradlew.bat :core:classes :lwjgl3:classes test
.\gradlew.bat :core:headless --args="--demo 30 42 --timer 120"
.\gradlew.bat :lwjgl3:verifyEvents --args="RU --cycle"
.\gradlew.bat :lwjgl3:verifyEvents --args="EN --cycle"
.\gradlew.bat :lwjgl3:verifyEvents --args="RU --demo 30 42 --timer 02:00"
.\gradlew.bat :lwjgl3:run --args="--demo 30 --timer 02:00"
.\gradlew.bat :lwjgl3:run --args="--cycle RU"
~~~
Проверить красную тревогу, журнал и сбор. После прибытия герои ждут. Сам бой относится к этапу 13.

## Выбор времени
В `--demo` передайте `--timer 120` или `--timer 02:00` для двух минут до боя.
Для готовых задач используйте `.\gradlew.bat :lwjgl3:demo15 -Ptimer=120` или
`.\gradlew.bat :lwjgl3:demo30 -Ptimer=120`. Параметр относится к одному запуску.
Отсчёт должен быть длиннее тревоги. При штатных 15 секундах минимум равен 16 секундам.
Таймер не меняет скорость мира. При 02:00 мирная жизнь продолжается 105 секунд.
Кадры проверки сохраняются в `lwjgl3/build/event-replay/`.

## Результаты
JDK 21, 86 тестов core и 1 тест lwjgl3 прошли без пропусков. Оконные повторы совпали
с симуляцией на каждом тике. В RU и EN проверены по 1050 тиков ускоренного цикла,
в RU с --demo 30 42 --timer 02:00 проверено 1800 тиков. Границы 1050 и 1200
подтверждены. В этом примере до тревоги дожили 19 героев, все добрались до арены.
Для demo15 и demo30 с -Ptimer=120 выполнена проверка конфигурации Gradle через --dry-run.
