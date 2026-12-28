# hmbs-apk-factory

Fabrica de APKs Android minimas via GitHub Actions, sin Gradle: compilacion manual con `aapt2` + `javac` + `d8` + `apksigner` (ver `plantilla/build.sh`).

## Uso

1. Ir a **Actions > Build APK > Run workflow**.
2. Llenar los inputs:
   - `nombre`: nombre de la app.
   - `descripcion`: texto que muestra la app en pantalla.
   - `jid`: opcional; si viene, se muestra debajo de la descripcion.
3. Al terminar, la APK (`hmbs-app.apk`, firmada con llave de depuracion generada en el runner) queda:
   - como **artifact** `apk-<run_number>` de la corrida, y
   - como **release asset** en el release con tag `apk-<run_number>`.

## Plantilla

- `plantilla/AndroidManifest.xml`
- `plantilla/src/com/hmbs/plantilla/MainActivity.java`
- `plantilla/res/values/strings.xml` (marcadores `__NOMBRE__`, `__DESCRIPCION__`, `__JID__` que el workflow reemplaza)
- `plantilla/build.sh`
