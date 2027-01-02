# Redink TV - Redink Rewind 2026 para Android

La app conserva la interfaz del reproductor, el control remoto rojo y la orientación horizontal automática en ambos sentidos. Requiere Android 8.0 (API 26) o posterior.

## Primera ejecución

En el primer inicio, la app consulta la Release pública `neave-videos-2027-01`, descarga los 196 volúmenes de la biblioteca (aprox. 4,92 GB), verifica cada archivo con SHA-256 y extrae los videos al almacenamiento privado de Redink TV.

Esta preparación se hace una sola vez. Después, la biblioteca queda disponible sin conexión. Si una descarga se interrumpe, los volúmenes ya verificados se conservan y se reutilizan al reintentar.

**Espacio:** reservá aproximadamente 10–12 GB libres para la descarga y extracción inicial. El espacio exacto depende del contenido comprimido de la colección. Mantené la aplicación abierta mientras termina la preparación.

La aplicación no incluye selector de archivos ni controles para importar, agregar o eliminar videos. La biblioteca es fija y está fijada en la Release `neave-videos-2027-01`.

## Reproducción

Los videos se almacenan en el directorio privado de la aplicación y se sirven al reproductor mediante solicitudes HTTP Range locales. La app conserva el encuadre del video y la rotación queda limitada a landscape.

Formatos reproducibles incluidos: MP4, M4V, WebM, OGV y OGG. Los AVI no se agregan a la lista porque Android WebView/Chromium no ofrece compatibilidad uniforme con ese contenedor.

## Compilar

```bash
python -m pip install Pillow
python android/prepare-android-icons.py
python android/sync-web-assets.py
cd android
gradle assembleDebug
```

El APK queda en `android/app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions compila y publica la versión Android.
