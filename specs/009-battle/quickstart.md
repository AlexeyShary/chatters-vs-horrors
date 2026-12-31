# Проверка этапа 10

Из корня в PowerShell на JDK 21 выполнить

~~~powershell
.\gradlew.bat --version
.\gradlew.bat :core:classes :lwjgl3:classes
.\gradlew.bat test
.\gradlew.bat :core:headless --args="--hunt RU"
.\gradlew.bat :lwjgl3:verifyEvents --args="RU --hunt"
.\gradlew.bat :lwjgl3:verifyEvents --args="EN --hunt"
.\gradlew.bat :lwjgl3:run --args="--hunt RU"
~~~

В окне 1600×900 проверить поиск, сближение, атаки и смерти, всплывающие значения,
три строки подписей и журнал. Для тревоги добавить номер тика после RU.
См. [контракт](contracts/hunt.md) и [сценарии](spec.md).

В режиме `--hunt` участвуют 11 охотников, начальное значение генератора — 42.
В [настройках](../../config/settings.json) параметры `showDamage` и `showDodge`
по умолчанию включены. Чтобы скрыть урон или уворот, задайте соответствующему
параметру значение `false` и перезапустите игру.

## Результаты проверки

На JDK 21 прошли 68 тестов core и 1 тест lwjgl3 без пропусков. Повторы RU и EN
совпали с симуляцией на протяжении 2600 тиков каждый. Контрольные кадры лежат
в `lwjgl3/build/event-replay/`. После тестов сравнить подписи с порчей и без неё
можно в `core/build/reports/labels.png`. Выдача порчи запланирована на этап 14.
