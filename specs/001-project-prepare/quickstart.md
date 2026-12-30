# Проверка этапа 02

Из корня в PowerShell выберите установленный JDK 21 через JAVA_HOME, если он отсутствует в PATH.
При первом запуске нужен доступ к репозиториям зависимостей либо заполненный кеш.

```powershell
git status -sb
.\.specify\scripts\powershell\check-prerequisites.ps1 -PathsOnly -Json
.\gradlew.bat --version
.\gradlew.bat :core:classes :lwjgl3:classes test
.\gradlew.bat test --rerun-tasks
git diff -- assets
git status -sb
```

Сверьте каталог с [spec.md](spec.md). Восстановление указателя и шаблоны описаны в [AGENTS.md](../../AGENTS.md).
В каждом модуле откройте build/reports/tests/test/index.html. Нужен хотя бы один выполненный
тест в каждом отчёте без ошибок и пропусков. Изменений ресурсов относительно исходного состояния быть не должно.
Для отрицательной проверки временно инвертируйте одну проверку в тесте core, запустите
` .\gradlew.bat :core:test`, проверьте имя теста и ненулевой $LASTEXITCODE. Верните проверку и повторите тесты.

## Результаты 30.12.2026

- SC-001. Две сессии нашли specs/001-project-prepare. Git сохранил feature/02-project-prepare и b10e07c.
- SC-002. JDK 21.0.2, Gradle 9.9.4. Первичная сборка и 2 теста прошли. При повторе
  индекс ещё содержал maps.zip, которого уже не было в assets. Тест выявил расхождение.
  В отдельной копии актуальных исходников и ресурсов два запуска с --offline и --rerun-tasks
  собрали оба модуля и выполнили по 2 теста без ошибок и пропусков. В индексе 107 путей.
  Имена и SHA-256 всех исходных ресурсов копии совпали до и после каждого запуска.
- SC-003. При инверсии проверки Gdx.app код возврата 1. В XML указан
  constructionRequiresNoGraphicsContext(). Исходная проверка восстановлена.
- SC-004. Проверены три шаблона и инструкция в AGENTS.md. В тихом режиме Gradle
  имя упавшего теста доступно в build/test-results/test/TEST-*.xml соответствующего модуля.
