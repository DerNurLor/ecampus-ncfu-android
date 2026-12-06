# Публикация My eCampus

1. Опубликуйте заполненный шаблон политики конфиденциальности на публичном HTTPS URL.
2. Запустите `./scripts/configure-release.sh`. Скрипт объяснит каждое поле, проверит URL и создаст либо проверит upload keystore.
3. Сохраните файл keystore и его пароли в двух независимых защищённых местах.
4. Запустите `./scripts/build-release.sh`.
5. Загрузите `release/my-ecampus-release.aab` в Google Play Internal testing. Для магазинов, принимающих APK, используйте `release/my-ecampus-release.apk`.

Секретная конфигурация по умолчанию хранится в `~/.gradle/my-ecampus-release.properties`, а не в проекте. Другой путь можно задать переменной `ECAMPUS_RELEASE_CONFIG`. Скрипт сборки прогоняет core/unit tests, Android Lint, R8/resource shrinking, собирает AAB и APK, проверяет обе подписи и создаёт SHA-256 суммы.

Google Play App Signing и upload key — разные роли: созданный здесь ключ предназначен для подтверждения загрузок. После включения Play App Signing финальную подпись распространяемого APK управляет Google Play.

Перед production rollout пройдите весь [чек-лист](RELEASE_CHECKLIST.md). Метаданные карточки находятся в `listing/ru-RU`; автоматически загрузить их без доступа к аккаунту магазина нельзя.
