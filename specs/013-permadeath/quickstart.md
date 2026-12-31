# Проверка этапа 14
Из корня в PowerShell на JDK 21 выполнить
~~~powershell
.\gradlew.bat --version
.\gradlew.bat :core:classes :lwjgl3:classes test
.\gradlew.bat :core:headless --args="--cycle RU --refill"
.\gradlew.bat :lwjgl3:verifyEvents --args="RU --cycle --refill"
.\gradlew.bat :lwjgl3:verifyEvents --args="EN --cycle --refill"
.\gradlew.bat :lwjgl3:run --args="--boss RU --refill"
.\gradlew.bat :lwjgl3:run --args="--demo 30 --timer 120 --refill"
~~~
Проверить отдельные записи о порче, один черепок у выживших, появление новых героев с уровнем 1 и без черепка, исчезновение старых тел. Повторить без флага и сравнить состав.

## Результаты проверки

JDK 21.0.2, Gradle 9.9.4. Сборка обоих модулей прошла. Пройдено 109 тестов core и 1 тест lwjgl3, пропусков нет.

В RU и EN оконный повтор с пополнением совпал с безоконным на 2400 тиках каждого языка. Четыре боя завершились на тиках 540, 1073, 1587 и 2087. В отдельном тесте после пяти побед у героя четыре уникальные порчи и 375 XP.

В демо с таймером 120 секунд и пополнением бой начался на тике 1200, выжил 21 герой из 30, состав восстановился до 30. В контрольном `--cycle RU` без флага после первой победы остались 23 героя, они же начали следующий бой.

Кадры проверки доступны локально в `lwjgl3/build/event-replay/cycle-RU-victory.png` и `cycle-EN-victory.png`. Осталась ручная приёмка владельцем.
