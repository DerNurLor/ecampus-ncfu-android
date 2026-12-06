<p align="center">
  <img src="docs/preview/hero.webp" alt="My eCampus — неофициальный Android-клиент eCampus СКФУ" width="100%">
</p>

<h1 align="center">My eCampus</h1>
<p align="center"><strong>Расписание, учёба и университетские сервисы СКФУ в одном приложении.</strong></p>
<p align="center"><code>Android 7.0+</code> · <a href="LICENSE">GPL-2.0</a> · <a href="https://github.com/DerNurLor/ecampus-ncfu-android/releases">Релизы</a></p>
<p align="center">
  <a href="README.en.md">English</a> ·
  <a href="#скриншоты">Скриншоты</a> ·
  <a href="#как-установить">Установка</a> ·
  <a href="docs/PUBLISHING.md">Публикация</a>
</p>

My eCampus — независимый Android-клиент для [eCampus СКФУ](https://ecampus.ncfu.ru/). Проверь, где следующая пара, открой конспект перед занятием или посмотри, что нового в уведомлениях. Чтобы узнать расписание группы, входить не нужно.

## Скриншоты

<p align="center">
  <a href="docs/preview/schedule.webp"><img src="docs/preview/schedule.webp" width="31%" alt="Расписание: дни недели, время и аудитории"></a>
  <a href="docs/preview/studies.webp"><img src="docs/preview/studies.webp" width="31%" alt="Учёба: предметы, семестры и оценки"></a>
  <a href="docs/preview/inbox.webp"><img src="docs/preview/inbox.webp" width="31%" alt="Уведомления eCampus в тёмной теме"></a>
</p>

<sub>Расписание · Предметы и оценки · Уведомления. Снимки реального интерфейса с демонстрационными данными; язык приложения — русский.</sub>

## Что внутри

| Раздел | Возможности |
| --- | --- |
| **Расписание** | Поиск группы, преподавателя или аудитории, режимы дня и недели, напоминания. Уже загруженное расписание группы доступно без интернета. |
| **Учёба** | Предметы и оценки в одном списке, зачётка по программам и семестрам, материалы с просмотром PDF и скачиванием. |
| **Карта** | Поиск корпусов и передача адреса в выбранное картографическое приложение. |
| **Сервисы** | Профиль, данные студента, Wi‑Fi, студенческий офис и уведомления eCampus. |
| **Оформление** | Светлая, тёмная и AMOLED-темы, выбор акцента и собственный цвет. |

Гостевой режим открывает публичное расписание и карту. Оценки, личные сообщения и другие данные аккаунта доступны после входа в eCampus. Фоновые уведомления зависят от действующей сессии, разрешений Android и настроек энергосбережения.

## Как установить

**Android 7.0 или новее.** Если к [релизу](https://github.com/DerNurLor/ecampus-ncfu-android/releases) приложен APK, скачай его оттуда. Если APK ещё нет, собери отладочную версию:

1. Установи JDK 17, Android SDK Platform 35 и Android SDK Build-Tools 37.0.0.
2. Открой проект в Android Studio и укажи путь к установленному SDK или настрой локальный `local.properties`.
3. Клонируй репозиторий и запусти сборку из корня проекта:

```bash
git clone https://github.com/DerNurLor/ecampus-ncfu-android.git
cd ecampus-ncfu-android
./gradlew :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. Сборка из публичного исходника использует ручной ввод защитного кода; локальная модель в Git не входит.

<details>
<summary><strong>Тесты и выпуск</strong></summary>

```bash
./scripts/test-core.sh
./gradlew :app:testDebugUnitTest
```

Нативный Android-интерфейс написан на Java, сборка — Gradle. Для установки через ADB: `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

[Публикация обновлений на GitHub](docs/PUBLISHING.md) · [Подписанная сборка для магазинов](store/README.md)

</details>

## О проекте

My eCampus не является официальным приложением СКФУ. Для работы используются сервисы университета; изменения на стороне портала могут временно влиять на доступность функций. У проекта нет собственного сервера для учётных данных. При сообщении о проблемах не прикладывай логины, пароли, cookie и снимки с личными данными.

[Сообщить об ошибке](https://github.com/DerNurLor/ecampus-ncfu-android/issues/new/choose) · [Сообщить о проблеме безопасности](SECURITY.md) · [Сторонние компоненты](THIRD_PARTY_NOTICES.md) · [Шаблон политики конфиденциальности для выпуска](store/privacy-policy-template.md)

Код проекта: [GPL-2.0](LICENSE). У сторонних компонентов свои лицензии.
