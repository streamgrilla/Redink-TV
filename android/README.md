# Redink TV - Redink Rewind 2026 para Android

La aplicación conserva la interfaz del reproductor y el control remoto rojo, dentro de una aplicación Android de pantalla completa.

## Orientación

La actividad usa `android:screenOrientation="sensorLandscape"`: el teléfono se mantiene en horizontal y puede girar entre las dos orientaciones apaisadas. No permite cambiar a vertical.

## Videos incluidos

La aplicación **no permite agregar ni importar videos desde el teléfono**. Reproduce exclusivamente los archivos incorporados al proyecto antes de compilar.

Colocá los videos que quieras incluir en la carpeta raíz `videos/` del repositorio. El flujo Android empaqueta sólo esos archivos en `assets/videos`; la aplicación los copia a su almacenamiento privado en el primer inicio y arma la lista de canales desde ellos. Los archivos no se agregan ni cambian después desde la interfaz de la app.

Formatos admitidos: MP4, M4V, WebM, OGV y OGG. AVI debe convertirse a MP4 antes de la compilación. Se recomienda MP4 H.264/AAC para una reproducción más uniforme.

**Importante:** el APK incorpora los videos dentro del paquete, por lo que su tamaño crece según la selección. La biblioteca de escritorio publicada en Releases ronda los 4,92 GB; no se incrusta automáticamente completa en un APK. Se incluyen únicamente los archivos que estén dentro de `videos/` al ejecutar el workflow.

## Compilar

```bash
python -m pip install Pillow
python android/prepare-android-icons.py
python android/package-videos.py
python android/sync-web-assets.py
cd android
gradle assembleDebug
```

El APK de depuración queda en `android/app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions compila y publica el APK en la Release Android. No se publica un APK vacío: el paso de empaquetado falla si no hay videos compatibles en la carpeta `videos/`.
