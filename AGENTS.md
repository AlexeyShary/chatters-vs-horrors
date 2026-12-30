# ChattersVsHorrors

Перед работой прочитай [Constitution](.specify/memory/constitution.md), [Roadmap](docs/ROADMAP.md)
и спецификацию текущего этапа. Игровые правила см. в [GDD](docs/GDD.md), ресурсы и карту —
в [ART_SPEC](docs/ART_SPEC.md). Общайся с владельцем и веди проектную документацию на русском.

## Git

В начале проверь `git status -sb` и текущий коммит. Работай в выбранной владельцем ветке.
Сохраняй чужие правки. Без прямого поручения не создавай и не переключай ветки, не делай
коммит, push или слияние. Не подключай автоматические Git-хуки Spec Kit.

## Spec Kit

Установлен Spec Kit 1.5.1 с интеграцией Codex. Повторная инициализация не требуется.
Номер каталога — порядковый номер спецификации. Номер этапа указан в её заголовке.
Перед записью сверь этап и Feature Branch в spec.md с поручением и текущей веткой.
При несовпадении найди нужную спецификацию в specs/ и не меняй файлы другого этапа.

Локальный указатель .specify/feature.json исключён из Git. Для существующей спецификации
в новой копии проекта укажи её каталог в текущем PowerShell. Пример для этапа 02:

```powershell
$env:SPECIFY_FEATURE_DIRECTORY = 'specs/001-project-prepare'
.\.specify\scripts\powershell\check-prerequisites.ps1 -PathsOnly -Json
```

Переменная имеет приоритет над указателем. При переходе к другой задаче очисти её
(`$env:SPECIFY_FEATURE_DIRECTORY = $null`). Для новой фичи используй $speckit-specify.
Для существующей продолжай с нужного шага. После уточнения требований с владельцем —
$speckit-clarify при необходимости, $speckit-plan, $speckit-tasks, $speckit-analyze,
$speckit-implement, проверки, обновление документации и ручная приёмка владельцем.
Шаблоны в .specify/templates/ — spec-template.md, plan-template.md и tasks-template.md.

## Проверки

Используй JDK 21 и Gradle Wrapper из корня проекта. Если Java отсутствует в PATH,
задай JAVA_HOME для текущей сессии, например `$env:JAVA_HOME = "$HOME\.jdks\openjdk-21.0.2"`
при наличии этой установки. Проверь `.\gradlew.bat --version`.
Команды для проверки модулей — `.\gradlew.bat :core:classes :lwjgl3:classes` и
`.\gradlew.bat test`. Проверь отчёт core/build/reports/tests/test/index.html и число
выполненных тестов. NO-SOURCE не подтверждает прохождение тестов.
В конце проверь `git diff --check` и `git status -sb`. Сообщи результаты и ограничения.
