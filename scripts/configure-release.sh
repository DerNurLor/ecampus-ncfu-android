#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CONFIG_FILE="${ECAMPUS_RELEASE_CONFIG:-${HOME}/.gradle/my-ecampus-release.properties}"
DEFAULT_KEYSTORE="${HOME}/.local/share/my-ecampus/upload-key.p12"

say() { printf '%s\n' "$*"; }
fail() { say "Ошибка: $*" >&2; exit 1; }
prompt() { local label="$1" default="$2" value; read -r -p "$label [$default]: " value; printf '%s' "${value:-$default}"; }
secret() { local label="$1" value; read -r -s -p "$label: " value; printf '\n' >&2; printf '%s' "$value"; }

command -v keytool >/dev/null || fail "keytool не найден. Установите JDK 17 или новее."
command -v curl >/dev/null || fail "curl не найден. Он нужен для проверки URL политики конфиденциальности."

say "Настройка release My eCampus"
say "Package ID — постоянный идентификатор в магазине. После первой публикации изменить его нельзя."
application_id="$(prompt "Package ID" "ru.ncfu.campus")"
[[ "$application_id" =~ ^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*){1,}$ ]] || fail "Package ID должен иметь вид ru.example.app и состоять из строчных латинских символов."

say "Version code — целое число, которое должно расти при каждом обновлении."
version_code="$(prompt "Version code" "4")"
[[ "$version_code" =~ ^[1-9][0-9]*$ ]] || fail "Version code должен быть положительным целым числом."
version_name="$(prompt "Публичная версия" "1.1.1")"
[[ "$version_name" =~ ^[0-9]+([.][0-9A-Za-z-]+){1,3}$ ]] || fail "Версия должна иметь вид 1.1.1."

say "Support email показывается пользователям магазина. Используйте адрес, который вы регулярно проверяете."
support_email="$(prompt "Support email" "")"
[[ "$support_email" =~ ^[^[:space:]@]+@[^[:space:]@]+\.[^[:space:]@]+$ ]] || fail "Некорректный email."
developer_name="$(prompt "Имя разработчика или организации" "My eCampus")"
[[ -n "$developer_name" ]] || fail "Имя разработчика не может быть пустым."
[[ "$developer_name" =~ ^[[:alnum:][:space:]._-]+$ ]] || fail "В имени разработчика допустимы буквы, цифры, пробел, точка, дефис и подчёркивание."

say "Privacy policy URL — публичная HTTPS-страница без авторизации."
say "Шаблон находится в store/privacy-policy-template.md; опубликуйте его, например, через GitHub Pages."
privacy_url="$(prompt "Privacy policy URL" "")"
[[ "$privacy_url" =~ ^https:// ]] || fail "Нужен публичный HTTPS URL."
if ! curl --fail --silent --show-error --location --max-time 15 --output /dev/null "$privacy_url"; then
    fail "URL политики недоступен. Сначала опубликуйте страницу и повторите запуск."
fi

keystore_file="$(prompt "Путь к upload keystore" "$DEFAULT_KEYSTORE")"
key_alias="$(prompt "Alias ключа" "my-ecampus-upload")"
[[ "$key_alias" =~ ^[A-Za-z0-9._-]+$ ]] || fail "Alias содержит недопустимые символы."
store_password="$(secret "Пароль keystore (минимум 12 символов)")"
[[ ${#store_password} -ge 12 ]] || fail "Пароль слишком короткий."
key_password="$(secret "Пароль ключа (для PKCS12 используйте тот же пароль)")"
[[ ${#key_password} -ge 12 ]] || fail "Пароль ключа слишком короткий."
[[ "$key_password" == "$store_password" ]] || fail "Для PKCS12 пароль ключа должен совпадать с паролем keystore."
[[ "$store_password" != *'\'* ]] || fail "Пароль не должен содержать обратную косую черту: она имеет служебное значение в properties-файле."

mkdir -p "$(dirname "$keystore_file")" "$(dirname "$CONFIG_FILE")" "$PROJECT_DIR/store/generated"
if [[ -f "$keystore_file" ]]; then
    RELEASE_STORE_PASSWORD="$store_password" keytool -list -storepass:env RELEASE_STORE_PASSWORD -keystore "$keystore_file" -alias "$key_alias" >/dev/null \
        || fail "Keystore или alias не прошли проверку."
else
    say "Создаю upload key. Сохраните keystore и пароли минимум в двух защищённых резервных копиях."
    dname="CN=${developer_name}, OU=Mobile, O=${developer_name}, L=Unknown, ST=Unknown, C=RU"
    RELEASE_STORE_PASSWORD="$store_password" RELEASE_KEY_PASSWORD="$key_password" keytool -genkeypair \
        -keystore "$keystore_file" -storetype PKCS12 -alias "$key_alias" -keyalg RSA -keysize 4096 \
        -validity 10000 -dname "$dname" -storepass:env RELEASE_STORE_PASSWORD -keypass:env RELEASE_KEY_PASSWORD
fi

umask 077
cat >"$CONFIG_FILE" <<EOF
APPLICATION_ID=$application_id
VERSION_CODE=$version_code
VERSION_NAME=$version_name
KEYSTORE_FILE=$keystore_file
KEYSTORE_PASSWORD=$store_password
KEY_ALIAS=$key_alias
KEY_PASSWORD=$key_password
EOF
chmod 600 "$CONFIG_FILE"

sed -e "s/{{DEVELOPER_NAME}}/$developer_name/g" -e "s/{{SUPPORT_EMAIL}}/$support_email/g" \
    "$PROJECT_DIR/store/privacy-policy-template.md" >"$PROJECT_DIR/store/generated/privacy-policy.md"
cat >"$PROJECT_DIR/store/generated/release-info.txt" <<EOF
Application ID: $application_id
Version: $version_name ($version_code)
Developer: $developer_name
Support email: $support_email
Privacy policy: $privacy_url
EOF

say "Готово. Секреты сохранены вне репозитория: $CONFIG_FILE (права 600)."
say "Следующий шаг: ./scripts/build-release.sh"
