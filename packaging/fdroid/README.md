# F-Droid packaging

| Field | Value |
|---|---|
| Application ID | `ru.ncfu.campus` |
| Candidate | My eCampus 1.1.2 (5) |
| Android | 7.0 (API 24) and later |
| Listing | [English and Russian Fastlane files](../../fastlane/metadata/android) |
| Inclusion request | [Draft](RFP.md) |

## Build and verification

With JDK 17+ and the Android SDK (platform 35, build-tools 37.0.0), run from
the root of a clean checkout:

```sh
ECAMPUS_RELEASE_CONFIG=/nonexistent/my-ecampus-fdroid.properties \
  ./gradlew :app:testReleaseUnitTest :app:lintRelease :app:assembleRelease
./scripts/test-core.sh
```

The Gradle output is `app/build/outputs/apk/release/app-release-unsigned.apk`.
Without a signing config no signing key or credentials are required. Release
builds omit the debug menu and the Google Play dependency metadata signing
block. Authentication continues to use the portal's verification prompt.
The app fetches live data directly from the NCFU portal; the optional campus
map uses 2GIS tiles. Offline cached data remains accessible without the portal.

### PDF viewer

The PDF.js application and bundled JavaScript can be regenerated; the Android
build still uses the checked-in assets. Use Node.js 26.14.0 to reproduce the
verified bundle:

```sh
git clone https://github.com/mozilla/pdf.js.git /tmp/my-ecampus-pdfjs
./packaging/fdroid/pdfjs-rebuild.sh /tmp/my-ecampus-pdfjs /tmp/my-ecampus-viewer
diff -qr app/src/main/assets/pdfjs /tmp/my-ecampus-viewer
```

The script pins the source commit, applies the app's page-position fix before
building, and uses the upstream npm lockfile. The comparison also includes four
**prebuilt** WebAssembly files copied from PDF.js, not compiled by this script.
The paths below are relative to the app's `assets/pdfjs` folder:

| Bundled file | Source checked for rebuilding |
|---|---|
| `web/wasm/jbig2.wasm` | [Mozilla JBIG2 wrapper](https://github.com/mozilla/pdf.js.jbig2/tree/15f6f9357c5e5e30285eb83aa08e5fe1a16ab77a) |
| `web/wasm/openjpeg.wasm` | [Mozilla OpenJPEG wrapper](https://github.com/mozilla/pdf.js.openjpeg/tree/d5f16ba380391d4e32b51834e2e0afa796e402d8) |
| `web/wasm/qcms_bg.wasm` | [Mozilla qcms wrapper](https://github.com/mozilla/pdf.js.qcms/tree/2ae4ee72334782928210ba4050e3e77d9b2d35be) |
| `web/wasm/quickjs-eval.wasm` | [Mozilla QuickJS wrapper](https://github.com/mozilla/pdf.js.quickjs/tree/e2c5bfc8194b16f5973eea5e4e025b67be3c1015) |

## Before submitting

1. Confirm the application license with the rights holder. The current repository
   specifies GPL v2 without an explicit “or later” grant; the app links
   Apache-2.0 libraries. See [the GNU compatibility guide](https://www.gnu.org/licenses/quick-guide-gplv3.html).
2. Compile the four PDF WebAssembly modules and their matching JavaScript
   glue from pinned sources in the packaging build (or confirm an expressly
   accepted source for the prebuilt dependencies). Run the F-Droid source scan
   again; don't suppress the four existing findings. Exercise PDF rendering,
   text selection/search and page-position restoration on Android.
3. Tag the final source and choose the signing route. To allow updates over
   the existing GitHub APK without uninstalling it, use an upstream-signed
   release only after F-Droid successfully verifies a reproducible build.
   An APK signed separately by F-Droid cannot update an install signed with
   the GitHub release key.
4. Sign in to GitLab and submit the [inclusion request](https://gitlab.com/fdroid/rfp/-/issues/new)
   or open a metadata MR after the above checks pass. See the [submission
   guide](https://f-droid.org/en/docs/Submitting_to_F-Droid_Quick_Start_Guide/)
   and the [inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/).
