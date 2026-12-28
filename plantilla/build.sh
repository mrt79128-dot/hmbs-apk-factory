#!/usr/bin/env bash
# Compilacion manual con aapt2 + javac + d8 + apksigner (sin Gradle).
# Uso: bash plantilla/build.sh [salida.apk]
# Antes de aapt2 se inyectan en el manifest SOLO los permisos que
# pida la descripcion (strings.xml): camara, microfono, ubicacion,
# notificaciones, burbuja (SYSTEM_ALERT_WINDOW), linterna, vibrar,
# internet, alarma y vpn. La compilacion aapt2 es la misma de antes.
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

# --- Permisos segun descripcion -> build/AndroidManifest.xml ---
python3 - <<'PY'
import html, re, unicodedata
s = open('plantilla/res/values/strings.xml', encoding='utf-8').read()
m = re.search(r'name="descripcion">(.*?)</string>', s, re.S)
desc = html.unescape(m.group(1)) if m else ''
d = ''.join(c for c in unicodedata.normalize('NFD', desc.lower())
            if unicodedata.category(c) != 'Mn')
print('Descripcion:', desc)
# (palabras clave, uses-permission, uses-feature)
REGLAS = [
    (['camara', 'foto', 'selfie'],
     ['CAMERA'], [('android.hardware.camera', 'false')]),
    (['microfono', 'grabar audio', 'grabadora', 'voz'],
     ['RECORD_AUDIO'], []),
    (['ubicacion', 'gps', 'mapa', 'localizacion'],
     ['ACCESS_FINE_LOCATION', 'ACCESS_COARSE_LOCATION'], []),
    (['notificacion', 'notificaciones'],
     ['POST_NOTIFICATIONS'], []),
    (['burbuja', 'flotante', 'sobre otras', 'encima de otras'],
     ['SYSTEM_ALERT_WINDOW'], []),
    (['linterna', 'flash'],
     ['CAMERA', 'FLASHLIGHT'],
     [('android.hardware.camera.flash', 'false')]),
    (['vibrar', 'vibracion'], ['VIBRATE'], []),
    (['internet', 'web', 'navegador', 'en linea'],
     ['INTERNET', 'ACCESS_NETWORK_STATE'], []),
    (['alarma', 'despertador', 'recordatorio'],
     ['POST_NOTIFICATIONS', 'SCHEDULE_EXACT_ALARM', 'VIBRATE'], []),
    # VPN local: el servicio ya declara BIND_VPN_SERVICE en el manifest;
    # aqui solo van los permisos de red que necesita.
    (['vpn'], ['INTERNET', 'ACCESS_NETWORK_STATE'], []),
]
perms, feats = [], []
for claves, ps, fs in REGLAS:
    if any(k in d for k in claves):
        perms += [p for p in ps if p not in perms]
        feats += [f for f in fs if f not in feats]
xml = ''.join(
    '    <uses-permission android:name="android.permission.%s" />\n' % p
    for p in perms)
xml += ''.join(
    '    <uses-feature android:name="%s" android:required="%s" />\n' % f
    for f in feats)
print('Permisos inyectados:', perms or '(ninguno)')
man = open('plantilla/AndroidManifest.xml', encoding='utf-8').read()
assert '<!--__PERMISOS__-->' in man, 'falta el marcador __PERMISOS__'
open('build/AndroidManifest.xml', 'w', encoding='utf-8').write(
    man.replace('<!--__PERMISOS__-->', xml.rstrip()))
PY

"$BUILD_TOOLS/aapt2" compile --dir plantilla/res -o build/res.zip
"$BUILD_TOOLS/aapt2" link \
  -o build/unsigned.apk \
  -I "$ANDROID_JAR" \
  --manifest build/AndroidManifest.xml \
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
