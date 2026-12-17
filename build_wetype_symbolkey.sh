#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JDK="${JDK_HOME:-$ROOT/jdk-17.0.2}"
PROJ="$ROOT/WeTypeSymbolKey"
BUILD="$ROOT/build"
OUT="$ROOT/WeTypeSymbolKey-1.0.2.apk"
KEYSTORE="$ROOT/wetype-symbolkey.keystore"

export JAVA_HOME="$JDK"
export PATH="$JDK/bin:$PATH"

BT_DIR="$(find "$ROOT/android-sdk" -type f -name aapt2 | head -n 1 | xargs dirname)"
ANDROID_JAR="$(find "$ROOT/android-sdk" -type f -name android.jar | head -n 1)"

if [[ -z "$BT_DIR" || -z "$ANDROID_JAR" ]]; then
  echo "Android build tools or android.jar missing" >&2
  exit 1
fi

rm -rf "$BUILD"
mkdir -p "$BUILD/stub-classes" "$BUILD/app-classes" "$BUILD/dex"

find "$PROJ/stub" -name '*.java' > "$BUILD/stub-sources.txt"
"$JDK/bin/javac" \
  -encoding UTF-8 -source 8 -target 8 \
  -cp "$ANDROID_JAR" \
  -d "$BUILD/stub-classes" \
  @"$BUILD/stub-sources.txt"

find "$PROJ/src" -name '*.java' > "$BUILD/app-sources.txt"
"$JDK/bin/javac" \
  -encoding UTF-8 -source 8 -target 8 \
  -cp "$ANDROID_JAR:$BUILD/stub-classes" \
  -d "$BUILD/app-classes" \
  @"$BUILD/app-sources.txt"

"$BT_DIR/aapt2" compile --dir "$PROJ/res" -o "$BUILD/res.zip"

"$BT_DIR/aapt2" link \
  -I "$ANDROID_JAR" \
  --manifest "$PROJ/AndroidManifest.xml" \
  -A "$PROJ/assets" \
  --java "$BUILD/gen" \
  --min-sdk-version 26 \
  --target-sdk-version 35 \
  -o "$BUILD/base.apk" \
  "$BUILD/res.zip"

"$BT_DIR/d8" \
  --min-api 26 \
  --output "$BUILD/dex" \
  $(find "$BUILD/app-classes" -name '*.class')

python3 - <<'PY'
import pathlib
import shutil
import zipfile

build = pathlib.Path("/home/user/.doubao/agent_mode/workspace/.sessions/38461027884246530/agents/m_0cwrZCW5PQG/build")
target = build / "with-dex.apk"
shutil.copyfile(build / "base.apk", target)
with zipfile.ZipFile(target, "a", zipfile.ZIP_DEFLATED) as apk:
    apk.write(build / "dex" / "classes.dex", "classes.dex")
PY

"$BT_DIR/zipalign" -p -f 4 "$BUILD/with-dex.apk" "$BUILD/aligned.apk"

if [[ ! -f "$KEYSTORE" ]]; then
  "$JDK/bin/keytool" -genkeypair \
    -keystore "$KEYSTORE" \
    -storepass android -keypass android \
    -alias wetype-key -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=WeTypeSymbolKey,O=Doubao,C=CN" >/dev/null 2>&1
fi

"$BT_DIR/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-pass pass:android \
  --key-pass pass:android \
  --out "$OUT" \
  "$BUILD/aligned.apk"

"$BT_DIR/apksigner" verify --print-certs "$OUT" >/dev/null
ls -lh "$OUT"
echo "BUILD_OK $OUT"
