# Redink TV - Redink Rewind 2026 para Android

La app conserva la interfaz del reproductor, el control remoto rojo y la orientación horizontal automática en ambos sentidos. Requiere Android 8.0 (API 26) o posterior.

## Biblioteca incluida en el APK

El APK incluye la misma biblioteca fija de videos que la versión Windows, después de ejecutar la preparación AVI a MP4 H.264. Los videos se guardan en `assets/videos/` y se sirven directamente desde el APK mediante solicitudes HTTP Range locales.

**No se descargan los 4,92 GB de archivos RAR en el primer inicio y no se extrae una segunda copia de la biblioteca en el teléfono.** La reproducción de los videos incluidos funciona sin conexión.

La lista es fija: la app no tiene selector de archivos ni controles para importar, agregar o eliminar videos. Para cambiar la biblioteca hay que incorporar los archivos al proyecto y generar una nueva versión.

## Reproducción

Los formatos incluidos son MP4, M4V, WebM, OGV y OGG. Los AVI originales no se empaquetan: se convierten a MP4 con el mismo proceso usado por Windows. Los MP4 se marcan como recursos sin compresión ZIP para que WebView pueda buscar por rangos sin copiar los videos al almacenamiento.

## Compilación local

```bash
python -m pip install Pillow
python import-videos.py
python restore-release-videos.py
python prepare-videos.py
python generate-playlist.py
python android/package-videos.py
python android/prepare-android-icons.py
python android/sync-web-assets.py
cd android
gradle assembleDebug
```

El APK queda en `android/app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions ejecuta la restauración y conversión, verifica que el APK contenga la biblioteca y publica el instalador Android.
