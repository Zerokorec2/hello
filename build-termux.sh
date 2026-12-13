#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
BUILD="$ROOT/build"
ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/android-sdk}}"
ANDROID_API="${ANDROID_API:-35}"
KEYSTORE="$ROOT/android/debug.keystore"
KEY_ALIAS="androiddebugkey"
STORE_PASS="android"
KEY_PASS="android"

fail() { echo "ERROR: $*" >&2; exit 1; }
find_tool() {
  local name="$1" found=""
  found="$(command -v "$name" 2>/dev/null || true)"
  if [[ -n "$found" ]]; then echo "$found"; return 0; fi
  if [[ -d "$ANDROID_HOME/build-tools" ]]; then
    found="$(find "$ANDROID_HOME/build-tools" -type f -name "$name" -perm -u+x 2>/dev/null | sort -V | tail -n 1 || true)"
  fi
  [[ -n "$found" ]] || return 1
  echo "$found"
}

ANDROID_JAR="$ANDROID_HOME/platforms/android-$ANDROID_API/android.jar"
[[ -f "$ANDROID_JAR" ]] || fail "Не найден $ANDROID_JAR. Установи платформу командой: sdkmanager \"platforms;android-$ANDROID_API\""
[[ -f "$KEYSTORE" ]] || fail "Не найден ключ подписи: $KEYSTORE"

AAPT2="${AAPT2:-$(find_tool aapt2 || true)}"
D8="${D8:-$(find_tool d8 || true)}"
APKSIGNER="${APKSIGNER:-$(find_tool apksigner || true)}"
for pair in "aapt2:$AAPT2" "d8:$D8" "apksigner:$APKSIGNER"; do
  [[ "${pair#*:}" != "" ]] || fail "Не найден инструмент ${pair%%:*}. Установи Android build-tools пакеты Termux."
done
command -v javac >/dev/null 2>&1 || fail "Не найден javac. Установи openjdk-21."
command -v zip >/dev/null 2>&1 || fail "Не найден zip. Установи пакет zip."

[[ -s "$ROOT/app/src/main/assets/index.html" ]] || fail "Нет app/src/main/assets/index.html"
compgen -G "$ROOT/app/src/main/assets/assets/*.js" >/dev/null || fail "Не найдены JS-файлы приложения"

rm -rf "$BUILD"
mkdir -p "$BUILD/compiled" "$BUILD/generated" "$BUILD/classes" "$BUILD/dex"

"$AAPT2" compile --dir "$ROOT/app/src/main/res" -o "$BUILD/compiled"
"$AAPT2" link \
  -o "$BUILD/base-unsigned.apk" \
  -I "$ANDROID_JAR" \
  --manifest "$ROOT/AndroidManifest.xml" \
  -A "$ROOT/app/src/main/assets" \
  --java "$BUILD/generated" \
  --min-sdk-version 24 \
  --target-sdk-version 34 \
  --version-code 3 \
  --version-name 1.2 \
  "$BUILD"/compiled/*.flat

javac -encoding UTF-8 -source 8 -target 8 \
  -classpath "$ANDROID_JAR" \
  -d "$BUILD/classes" \
  "$ROOT/app/src/main/java/com/mera/calc/MainActivity.java"

mapfile -t CLASS_FILES < <(find "$BUILD/classes" -type f -name '*.class' -print)
((${#CLASS_FILES[@]} > 0)) || fail "javac не создал .class-файлы"
"$D8" --min-api 24 --lib "$ANDROID_JAR" --output "$BUILD/dex" "${CLASS_FILES[@]}"
[[ -s "$BUILD/dex/classes.dex" ]] || fail "D8 не создал classes.dex"

cp "$BUILD/base-unsigned.apk" "$BUILD/app-unsigned.apk"
(
  cd "$BUILD/dex"
  zip -q -u "$BUILD/app-unsigned.apk" classes.dex
)
"$APKSIGNER" sign \
  --ks "$KEYSTORE" \
  --ks-key-alias "$KEY_ALIAS" \
  --ks-pass "pass:$STORE_PASS" \
  --key-pass "pass:$KEY_PASS" \
  --out "$BUILD/Mera.apk" \
  "$BUILD/app-unsigned.apk"
"$APKSIGNER" verify --verbose --print-certs "$BUILD/Mera.apk"
echo
echo "ГОТОВО: $BUILD/Mera.apk"
echo "Примечание: zipalign не используется — в стандартном репозитории Termux его может не быть."
ls -lh "$BUILD/Mera.apk"
