<p align="center">
  <img src="docs/preview/hero.webp" alt="My eCampus — unofficial Android client for NCFU eCampus" width="100%">
</p>

<h1 align="center">My eCampus</h1>
<p align="center"><strong>The NCFU timetable, coursework, and campus services in one Android app.</strong></p>
<p align="center"><code>Android 7.0+</code> · <a href="LICENSE">GPL-2.0</a> · <a href="https://github.com/DerNurLor/ecampus-ncfu-android/releases">Releases</a></p>
<p align="center">
  <a href="README.md">Русский</a> ·
  <a href="#screenshots">Screenshots</a> ·
  <a href="#installation">Installation</a> ·
  <a href="docs/PUBLISHING.md">Publishing guide (RU)</a>
</p>

My eCampus is an independent Android client for [NCFU's eCampus portal](https://ecampus.ncfu.ru/). Find your next class, open lecture notes, or check university messages. You can look up a group's timetable without signing in.

## Screenshots

<p align="center">
  <a href="docs/preview/schedule.webp"><img src="docs/preview/schedule.webp" width="31%" alt="Timetable with teaching days, class times, and rooms"></a>
  <a href="docs/preview/studies.webp"><img src="docs/preview/studies.webp" width="31%" alt="Studies screen with subjects, term selection, and grades"></a>
  <a href="docs/preview/inbox.webp"><img src="docs/preview/inbox.webp" width="31%" alt="eCampus notifications in dark mode"></a>
</p>

<sub>Timetable · Subjects and grades · Notifications. Screenshots show the actual Russian-language interface with sample data.</sub>

## Features

| Area | What you can do |
| --- | --- |
| **Timetable** | Find a group, teacher, or room; switch between day and week views; and set class reminders. Previously loaded group timetables are available offline. |
| **Studies** | View subjects and grades together, browse the gradebook by program and term, and read PDFs or download course materials. |
| **Campus map** | Find university buildings and open their addresses in your preferred maps app. |
| **Services** | Access your profile, student details, Wi‑Fi information, student office services, and eCampus notifications. |
| **Appearance** | Choose light, dark, or AMOLED mode and pick an accent or set your own. |

Guest mode provides access to the public timetable and campus map. Grades, private messages, and other account data require an eCampus sign-in. Background notifications depend on a valid session, Android permissions, and battery settings.

## Installation

**Android 7.0 or later.** Download an APK from [Releases](https://github.com/DerNurLor/ecampus-ncfu-android/releases) if one is attached. Otherwise, build a debug APK:

1. Install JDK 17, Android SDK Platform 35, and Android SDK Build-Tools 37.0.0.
2. Open the project in Android Studio and point it to your SDK, or configure a local `local.properties` file.
3. Clone the repository and build from its root:

```bash
git clone https://github.com/DerNurLor/ecampus-ncfu-android.git
cd ecampus-ncfu-android
./gradlew :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. Builds from the public source use manual entry of the verification code; the local model is not included in Git.

<details>
<summary><strong>Tests and release builds</strong></summary>

```bash
./scripts/test-core.sh
./gradlew :app:testDebugUnitTest
```

The native Android UI is written in Java and built with Gradle. To install with ADB: `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

[Publishing updates to GitHub (RU)](docs/PUBLISHING.md) · [Signed builds for app stores (RU)](store/README.md)

</details>

## About

My eCampus is not an official NCFU app. It uses university services, so changes to the university portal may temporarily affect some features. The project does not operate a server to collect credentials. When reporting bugs, do not attach passwords, cookies, or screenshots with personal information.

[Report a bug](https://github.com/DerNurLor/ecampus-ncfu-android/issues/new/choose) · [Report a security issue](SECURITY.md) · [Third-party notices](THIRD_PARTY_NOTICES.md) · [Privacy policy template for releases (RU)](store/privacy-policy-template.md)

Project code: [GPL-2.0](LICENSE). Third-party components retain their own licenses.
