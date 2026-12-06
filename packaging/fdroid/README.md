# F-Droid packaging

| Field | Value |
|---|---|
| Application ID | `ru.ncfu.campus` |
| Build recipe | [ru.ncfu.campus.yml](ru.ncfu.campus.yml) |
| Candidate source | `v1.1.2-fdroid` (version code 5) |
| Android | 7.0 (API 24) and later |
| Listing | [English and Russian Fastlane files](../../fastlane/metadata/android) |
| Inclusion request text | [RFP.md](RFP.md) |

## Build on Linux x86_64

Use a disposable checkout, JDK 17+, Android SDK Platform 35, Build-Tools 35.0.0
and the host packages from the recipe. No signing key is needed. The GitHub
build uses checked-in PDF assets; the F-Droid recipe removes them **before**
the source scan and regenerates them **after** it. No scanner exclusions
are used. To reproduce the same sequence locally:

```sh
git clone --branch v1.1.2-fdroid https://github.com/DerNurLor/ecampus-ncfu-android.git
cd ecampus-ncfu-android
find app/src/main/assets/pdfjs -depth -delete
# Run the F-Droid source scan at this point. It also removes Gradle Wrapper
# binaries: use the installed Gradle 8.7 command if the scanner removed them.
./packaging/fdroid/build-pdfjs.sh
ECAMPUS_RELEASE_CONFIG=/nonexistent/my-ecampus-fdroid.properties \
  gradle :app:testReleaseUnitTest :app:lintRelease :app:assembleRelease
./scripts/test-core.sh
```

The output is `app/build/outputs/apk/release/app-release-unsigned.apk`.
Alternatively, provide the recipe under `metadata/ru.ncfu.campus.yml` to
`fdroid build ru.ncfu.campus:5`. The app uses the portal's manual verification
prompt; release builds omit the debug menu and the Google Play dependencies
signing block.

### PDF.js source build

The hook fetches the pinned [PDF.js release source](https://github.com/mozilla/pdf.js/tree/0a4153349dc473ba950fc17941c5ca7eda43c1de),
applies the app's page-position fix, and builds the viewer with its npm
lockfile and four freshly compiled WebAssembly modules and paired JS glue.
Compiler downloads are versioned and checked; `ECAMPUS_PDF_TOOLCHAIN_CACHE`
can point at a cache **outside** the source checkout. npm and Cargo fetch
locked build dependencies; they are not shipped with the app.

| Module | Wrapper source | Compiler |
|---|---|---|
| JBIG2 / CCITT | [Mozilla / PDFium](https://github.com/mozilla/pdf.js.jbig2/tree/d11108f08f8a979b3ff9cbc209783ab05927c37b) | Emscripten 6.0.8 |
| JPEG 2000 | [Mozilla / OpenJPEG](https://github.com/mozilla/pdf.js.openjpeg/tree/d5f16ba380391d4e32b51834e2e0afa796e402d8) | Emscripten 6.0.8 |
| ICC color management | [Mozilla / qcms](https://github.com/mozilla/pdf.js.qcms/tree/2ae4ee72334782928210ba4050e3e77d9b2d35be) | Rust 1.97.1, wasm-bindgen 0.2.126, Binaryen 130 |
| PDF forms sandbox | [Mozilla / QuickJS](https://github.com/mozilla/pdf.js.quickjs/tree/e2c5bfc8194b16f5973eea5e4e025b67be3c1015) | Emscripten 6.0.0 |

## License, network and updates

The application code is [GPL-3.0-or-later](../../LICENSE). Third-party
components keep their [original licenses](../../THIRD_PARTY_NOTICES.md).
Fresh university data requires NCFU's portal and the optional map uses 2GIS
tiles. The recipe proposes the `NonFreeNet` label for review.

This source candidate is not claimed to be bit-identical to the GitHub APK.
The recipe does not request upstream signature verification. If accepted
with an F-Droid signature, it will not update over the GitHub APK because
Android requires matching signing keys. Subsequent F-Droid versions should
have their own tested recipe and an increased version code. The recipe keeps
automatic updates off until release packaging is aligned across channels.
