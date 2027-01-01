# Файл save/characters.json
Объект с массивом characters. Каждая запись содержит displayName, xp и snapshot с полями base, job.fields, personality.fields, thresholds и effects. Эффект содержит id и parameters. Кодировка UTF-8.
Обычный запуск открывает пустой мир при отсутствии файла. Только --demo с --save создаёт исходную группу при отсутствии файла. Существующий пустой массив сохраняет пустой мир. Обычные демо не касаются файла.
