#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export ROOT
JDK="${JDK_HOME:-$ROOT/jdk-17.0.2}"
PROJ="$ROOT/WeTypeSymbolKey"
BUILD="$ROOT/build"
OUT="$ROOT/WeTypeSymbolKey-1.0.4.apk"
KEYSTORE="$ROOT/wetype-symbolkey.keystore"
LIB_DIR="$ROOT/libxposed-api"
LIB_API_JAR="$LIB_DIR/api-102.0.0.jar"
LIB_API_AAR="$LIB_DIR/api-102.0.0.aar"

export JAVA_HOME="$JDK"
export PATH="$JDK/bin:$PATH"

BT_DIR="$(find "$ROOT/android-sdk" -type f -name aapt2 | head -n 1 | xargs dirname)"
ANDROID_JAR="$(find "$ROOT/android-sdk" -type f -name android.jar | head -n 1)"

if [[ -z "$BT_DIR" || -z "$ANDROID_JAR" ]]; then
  echo "Android build tools or android.jar missing" >&2
  exit 1
fi

if [[ ! -f "$LIB_API_JAR" ]]; then
  mkdir -p "$LIB_DIR"
  curl -L --fail --silent --show-error \
    -o "$LIB_API_AAR" \
    "https://repo1.maven.org/maven2/io/github/libxposed/api/102.0.0/api-102.0.0.aar"
  python3 - "$LIB_DIR" <<'PY'
import pathlib
import sys
import zipfile

lib_dir = pathlib.Path(sys.argv[1])
with zipfile.ZipFile(lib_dir / "api-102.0.0.aar") as aar:
    aar.extract("classes.jar", lib_dir)
(lib_dir / "classes.jar").rename(lib_dir / "api-102.0.0.jar")
PY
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
  -cp "$ANDROID_JAR:$LIB_API_JAR:$BUILD/stub-classes" \
  -d "$BUILD/app-classes" \
  @"$BUILD/app-sources.txt"

"$BT_DIR/aapt2" compile --dir "$PROJ/res" -o "$BUILD/res.zip"

"$BT_DIR/aapt2" link \
  -I "$ANDROID_JAR" \
  --manifest "$PROJ/AndroidManifest.xml" \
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
import os
import pathlib
import shutil
import zipfile

root = pathlib.Path(os.environ["ROOT"])
build = root / "build"
target = build / "with-dex.apk"
shutil.copyfile(build / "base.apk", target)
with zipfile.ZipFile(target, "a", zipfile.ZIP_DEFLATED) as apk:
    apk.write(build / "dex" / "classes.dex", "classes.dex")
    resources_root = root / "WeTypeSymbolKey" / "resources"
    if resources_root.exists():
        for resource in resources_root.rglob("*"):
            if resource.is_file():
                apk.write(resource, resource.relative_to(resources_root).as_posix())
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
