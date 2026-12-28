#!/usr/bin/env bash
# Compilacion manual con aapt2 + javac + d8 + apksigner (sin Gradle).
# Uso: bash plantilla/build.sh [salida.apk]
set -euo pipefail

SALIDA="${1:-hmbs-app.apk}"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK" ]; then
  echo "No se encontro el Android SDK (ANDROID_HOME / ANDROID_SDK_ROOT)" >&2
  exit 1
fi

BUILD_TOOLS="$(ls -d "$SDK"/build-tools/* | sort -V | tail -n 1)"
ANDROID_JAR="$(ls "$SDK"/platforms/android-*/android.jar | sort -V | tail -n 1)"
echo "Build-tools: $BUILD_TOOLS"
echo "android.jar: $ANDROID_JAR"

rm -rf build
mkdir -p build/gen build/classes build/dex

"$BUILD_TOOLS/aapt2" compile --dir plantilla/res -o build/res.zip
"$BUILD_TOOLS/aapt2" link \
  -o build/unsigned.apk \
  -I "$ANDROID_JAR" \
  --manifest plantilla/AndroidManifest.xml \
  --java build/gen \
  build/res.zip

find plantilla/src build/gen -name '*.java' > build/sources.txt
javac -source 8 -target 8 -bootclasspath "$ANDROID_JAR" -d build/classes @build/sources.txt

find build/classes -name '*.class' -print0 | xargs -0 "$BUILD_TOOLS/d8" --lib "$ANDROID_JAR" --output build/dex

(cd build/dex && zip -q ../unsigned.apk classes.dex)
"$BUILD_TOOLS/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk

# Llave de depuracion generada al vuelo en el runner (no es un secreto).
keytool -genkeypair -v \
  -keystore build/debug.keystore \
  -storepass android -keypass android \
  -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=Android Debug,O=HMBS,C=MX"

"$BUILD_TOOLS/apksigner" sign \
  --ks build/debug.keystore \
  --ks-pass pass:android --key-pass pass:android \
  --out "$SALIDA" build/aligned.apk
"$BUILD_TOOLS/apksigner" verify --verbose "$SALIDA"
ls -lh "$SALIDA"
