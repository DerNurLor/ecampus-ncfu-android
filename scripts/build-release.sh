#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CONFIG_FILE="${ECAMPUS_RELEASE_CONFIG:-${HOME}/.gradle/my-ecampus-release.properties}"
[[ -f "$CONFIG_FILE" ]] || { echo "Сначала запустите ./scripts/configure-release.sh" >&2; exit 1; }
chmod 600 "$CONFIG_FILE"

required=(APPLICATION_ID VERSION_CODE VERSION_NAME KEYSTORE_FILE KEYSTORE_PASSWORD KEY_ALIAS KEY_PASSWORD)
for key in "${required[@]}"; do
    grep -q "^${key}=.\+" "$CONFIG_FILE" || { echo "В $CONFIG_FILE отсутствует $key" >&2; exit 1; }
done

keystore_file="$(sed -n 's/^KEYSTORE_FILE=//p' "$CONFIG_FILE")"
[[ -f "$keystore_file" ]] || { echo "Keystore не найден: $keystore_file" >&2; exit 1; }

cd "$PROJECT_DIR"
./scripts/test-core.sh
./gradlew --no-daemon :app:testReleaseUnitTest :app:lintRelease :app:bundleRelease :app:assembleRelease

aab="app/build/outputs/bundle/release/app-release.aab"
apk="app/build/outputs/apk/release/app-release.apk"
[[ -s "$aab" && -s "$apk" ]] || { echo "Release-артефакты не созданы" >&2; exit 1; }
aab_verification="$(LC_ALL=C jarsigner -verify -certs "$aab" 2>&1)"
grep -q "jar verified" <<<"$aab_verification" || { echo "Подпись AAB не прошла проверку" >&2; exit 1; }

sdk_root="${ANDROID_HOME:-}"
if [[ ! -d "$sdk_root/build-tools" ]]; then sdk_root="$PROJECT_DIR/.android-sdk"; fi
build_tools="$(find "$sdk_root/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)"
[[ -x "$build_tools/apksigner" ]] || { echo "apksigner не найден" >&2; exit 1; }
"$build_tools/apksigner" verify --verbose --print-certs "$apk"

mkdir -p release
cp "$aab" "release/my-ecampus-release.aab"
cp "$apk" "release/my-ecampus-release.apk"
sha256sum release/my-ecampus-release.aab release/my-ecampus-release.apk >release/SHA256SUMS
echo "Готово: release/my-ecampus-release.aab (Google Play)"
echo "Готово: release/my-ecampus-release.apk (другие магазины)"
