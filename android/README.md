# Redink TV - Redink Rewind 2026 para Android

La aplicación conserva la interfaz web del reproductor y su control remoto rojo, dentro de una aplicación Android de pantalla completa.

## Orientación

La actividad usa `android:screenOrientation="sensorLandscape"`: el teléfono se mantiene en horizontal y puede girar entre las dos orientaciones apaisadas. No permite cambiar a vertical.

## Biblioteca de videos

Los videos no se incluyen en el APK. La biblioteca principal de escritorio ronda los 4,92 GB y no debe incrustarse en el paquete instalable. En Android, abrí **REMOTE → IMPORTAR VIDEOS DEL TELÉFONO** y seleccioná varios archivos de video. La aplicación los copia a su almacenamiento privado y genera la lista de canales automáticamente.

Formatos aceptados por la importación: MP4, M4V, WebM, OGV y OGG. Para una reproducción más uniforme se recomienda MP4 H.264/AAC. El APK no convierte archivos AVI; convertí esos archivos a MP4 antes de importarlos.

El reproductor mantiene el encuadre completo de cada video y permite cambiar de canal, reproducir/pausar, buscar en la línea de tiempo, controlar volumen, velocidad y repetición. Las búsquedas de tiempo se sirven con solicitudes HTTP Range parciales desde el almacenamiento local.

## Compilar localmente

Desde la raíz del repositorio:

```bash
python -m pip install Pillow
python android/prepare-android-icons.py
python android/sync-web-assets.py
cd android
gradle assembleDebug
```

El APK de depuración queda en `android/app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions realiza estas tareas y publica el APK como artefacto y en una Release de Android.
