# NEAVE TV — HTML local

Recreación de la experiencia clásica: el video ocupa toda la ventana, se reproduce desde archivos locales y un clic sobre la pantalla cambia a otro canal aleatorio.

## Agregar tus propios videos

No necesitás nombres especiales ni editar el HTML. Copiá tus archivos a la carpeta `videos/`. El nombre del archivo se muestra exactamente como está escrito en la carpeta, incluida la extensión:

- `vacaciones.mp4` → canal “vacaciones.mp4”
- `Mi video.webm` → canal “Mi video.webm”
- `concierto-2025.mp4` → canal “concierto-2025.mp4”

Formatos detectados: `.mp4`, `.m4v`, `.webm`, `.ogv` y `.ogg`. Para máxima compatibilidad se recomienda MP4 con video H.264 y audio AAC, o WebM con VP8/VP9.

Después de agregar, borrar o renombrar videos, detené el servidor con `Ctrl+C` y volvé a ejecutar `./start.sh`. El script genera `videos.json` automáticamente e incluye cualquier archivo compatible dentro de `videos/`.

## Descargar videos desde enlaces directos autorizados

Además de copiar archivos a `videos/`, podés automatizar descargas desde enlaces HTTPS directos a archivos multimedia. Editá `videos-downloads.txt` y agregá una línea por video con este formato:

```text
Nombre exacto.mp4|https://servidor.example/descargas/video.mp4
Otro video.webm|https://servidor.example/descargas/otro-video.webm
```

Al ejecutar `./start.sh`, `download-videos.sh` descarga los archivos que todavía no existan en `videos/`. Conserva los archivos existentes, comprueba que la respuesta no sea una página HTML y luego `generate-playlist.py` los añade al selector del control remoto. Si un enlace falla, el script informa el error y continúa con los demás.

## Importante sobre los nueve enlaces de YouTube

Los nueve enlaces compartidos están guardados en `youtube-links.txt` con sus títulos. Ese archivo es un catálogo de referencias: **no contiene los archivos de video**. El actualizador `update-youtube-titles.py` consulta los títulos públicos mediante el endpoint oEmbed de YouTube; no descarga contenido audiovisual.

Los enlaces `youtube.com/watch` y `youtube.com/shorts` son páginas de reproducción, no URLs directas a archivos MP4/WebM. La autorización del creador por sí sola no sustituye las condiciones de YouTube: sus términos establecen que la descarga fuera de las funciones del servicio requiere autorización del propio servicio y, cuando corresponda, de los titulares de derechos. La ayuda oficial de YouTube indica que desde Studio pueden descargarse los videos que subiste vos, no los de otros usuarios:

- https://www.youtube.com/t/terms
- https://support.google.com/youtube/answer/56100

Para tener esos nueve videos como archivos locales, pedile a cada titular el archivo original o una URL HTTPS directa autorizada de descarga y agregala a `videos-downloads.txt`. Si alguno es un video que subiste vos, podés descargarlo desde YouTube Studio o Google Takeout.

## Controles

### Pantalla principal
- Un clic en la pantalla cambia a otro canal aleatorio.
- No hay controles nativos ni interfaz de YouTube.
- Los videos locales se reproducen desde archivos de `videos/`.

### Control remoto

La pestaña **REMOTE** abre un panel estilo reproductor de video con:
- Barra de progreso para buscar cualquier posición.
- Tiempo transcurrido y duración.
- Reproducir y pausar.
- Volver al inicio.
- Activar/desactivar loop.
- Volumen y silencio.
- Velocidad de reproducción (0.5× a 2×).
- Canal anterior y siguiente.
- Lista desplegable con todos los videos locales, mostrando el nombre exacto de cada archivo.

La lista de videos aparece únicamente cuando abrís el control remoto. La pestaña cerrada usa un ícono de mando a distancia.

## Ejecutar en GitHub Codespaces

1. Abrí Codespaces en este repositorio.
2. En la terminal, ejecutá:

   ```bash
   chmod +x start.sh
   ./start.sh
   ```

3. El script actualiza los títulos de YouTube, descarga las URLs HTTPS directas configuradas en `videos-downloads.txt`, y genera `videos.json` a partir de los archivos reales en `videos/`.
4. Abrí **PORTS / PUERTOS**, buscá el puerto `8000` y pulsá **Open in Browser**.

**Si eliminaste los archivos de muestra y no agregaste videos propios ni URLs directas, la carpeta `videos/` quedará vacía.** Los nueve enlaces de YouTube no se convierten automáticamente en archivos locales.

## Créditos

Los créditos y licencias de los videos deben añadirse cuando corresponda. Para videos propios, podés incluir la información de atribución junto a su archivo.

## Cambio automático de canal

Por defecto, cuando un video termina, Neave TV selecciona y reproduce automáticamente otro canal. Si solo hay un video local, vuelve a reproducirlo para evitar que la pantalla quede detenida. La opción **LOOP** del control remoto permite repetir el mismo video; está desactivada por defecto.
