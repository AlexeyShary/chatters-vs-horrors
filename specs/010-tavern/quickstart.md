# Проверка этапа 11
Из корня на JDK 21 выполнить
~~~powershell
.\gradlew.bat --version
.\gradlew.bat :core:classes :lwjgl3:classes test
.\gradlew.bat :core:headless --args="--tavern RU"
.\gradlew.bat :lwjgl3:verifyEvents --args="RU --tavern"
.\gradlew.bat :lwjgl3:verifyEvents --args="EN --tavern"
.\gradlew.bat :lwjgl3:run --args="--tavern RU"
.\gradlew.bat :lwjgl3:run --args="--demo 30 42"
~~~
Проверить питьё, ссору, выход двоих на площадку, удары, журнал и возврат. В общем демо проверить все зоны.

## Результаты
На JDK 21 прошли 78 тестов core и 1 тест lwjgl3, без пропусков. Повторы таверны RU и EN
и общего демо RU совпали с симуляцией на каждом из 2600 тиков. В таверне при seed 42
осталось 20 из 23 героев, в журнале 441 сообщение в каждом языке. Это контрольный
пример для текущих данных. Статистическая проверка баланса запланирована на этап 16.
Кадры двух одновременных драк сохранены в `lwjgl3/build/event-replay/tavern-RU-pairs.png`
и `lwjgl3/build/event-replay/tavern-EN-pairs.png`.
