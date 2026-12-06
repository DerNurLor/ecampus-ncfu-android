# Request for packaging: My eCampus

Draft for the F-Droid RFP tracker. **Do not mark compliance or submit until the
license, source-build and release-tag checks in [the packaging guide](README.md)
are complete.**

- [ ] The app complies with the F-Droid inclusion criteria.
- [x] The app is not already in the repository or the request tracker.
- [x] The upstream source repository includes Fastlane metadata.
- [ ] The original author has confirmed inclusion and the release license.

**Application ID:** `ru.ncfu.campus`

```yaml
Categories:
  - Science & Education
License: # Fill in the confirmed SPDX identifier for the tagged release.
AuthorName: DerNurLor
SourceCode: https://github.com/DerNurLor/ecampus-ncfu-android
IssueTracker: https://github.com/DerNurLor/ecampus-ncfu-android/issues
Changelog: https://github.com/DerNurLor/ecampus-ncfu-android/releases
AutoName: My eCampus
RepoType: git
Repo: https://github.com/DerNurLor/ecampus-ncfu-android.git
AntiFeatures:
  NonFreeNet:
    en-US: Live university data comes from NCFU's online portal; the optional campus map uses 2GIS tiles.
    ru-RU: Актуальные данные загружаются с портала СКФУ; карта корпусов использует тайлы 2ГИС.
```

**Why include this app?** Students can browse and cache their timetable and use
university services from an independent client with a public source repository.

**Summary:** Schedules, grades and campus services for NCFU students

**Description:** My eCampus is an unofficial student app for North-Caucasus
Federal University. In guest mode, browse the public timetable by group, teacher
or classroom. Sign in to use student features such as grades, the gradebook,
messages, notifications and course materials. The app can show previously
cached data offline. Fresh university data requires the NCFU portal. The
optional campus map uses 2GIS tiles.
