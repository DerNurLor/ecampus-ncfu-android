# Request for packaging: My eCampus

- [x] The upstream source is available under GPL-3.0-or-later.
- [x] The original author has confirmed inclusion and the release license.
- [x] The app is not already in the repository or the request tracker.
- [x] The upstream repository includes localized Fastlane metadata.

- **Application ID:** `ru.ncfu.campus`
- **Category:** Science & Education
- **Summary:** Schedules, grades and campus services for NCFU students
- **Source and issue tracker:** https://github.com/DerNurLor/ecampus-ncfu-android
- **Candidate:** 1.1.2 (5) — https://github.com/DerNurLor/ecampus-ncfu-android/tree/v1.1.2-fdroid
- **Build recipe:** https://github.com/DerNurLor/ecampus-ncfu-android/blob/v1.1.2-fdroid/packaging/fdroid/ru.ncfu.campus.yml

My eCampus is an unofficial student app for North-Caucasus Federal University.
The guest mode provides public timetables by group, teacher or classroom.
Students can also sign in to use grades, the gradebook, messages, notifications
and course materials. Previously cached data can be viewed offline.

**Network:** Live data requires NCFU's university portal. The optional campus
map uses 2GIS tiles. The build recipe proposes `NonFreeNet` for review.

**Source build:** The recipe removes the prebuilt PDF.js bundle before scanning
and rebuilds the viewer and all four WebAssembly modules from pinned sources.
Release builds omit the developer menu and use the portal's manual verification
prompt. GitHub and F-Droid signatures are not expected to match; the recipe is
for an F-Droid-signed build, not for verifying the GitHub APK.
