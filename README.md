# NEAVE TV — HTML local

Recreación de la experiencia clásica: el video ocupa toda la ventana, se reproduce desde archivos locales y un clic sobre la pantalla cambia a otro canal aleatorio.

## Importar tu archivo ZIP de videos

Si GitHub no te permite subir los MP4 desde la página web, no subas el ZIP al formulario del repositorio. Subí `videos.zip` directamente al espacio de trabajo de Codespaces:

1. Descargá el ZIP con tus videos.
2. Abrí este repositorio en GitHub Codespaces.
3. Arrastrá `videos.zip` al explorador de archivos de Codespaces, en la raíz del proyecto (al mismo nivel que `start.sh`).
4. En la terminal ejecutá:

   ```bash
   git pull origin main
   chmod +x start.sh
   ./start.sh
   ```

5. `start.sh` ejecutará `import-videos.py`, que extraerá los MP4/WebM de `videos.zip` a `videos/`, manteniendo los nombres originales. Luego generará `videos.json` y abrirá el servidor en el puerto 8000.

El ZIP debe llamarse exactamente `videos.zip` y quedar en la raíz del proyecto. El archivo ZIP está incluido en `.gitignore`, así que no se añadirá accidentalmente al repositorio. Los videos extraídos quedan en `videos/`.

## Guardar los videos en GitHub para conservarlos en el repositorio

Después de extraerlos, podés guardarlos con Git desde la terminal de Codespaces:

```bash
git add videos/
git commit -m "Add local Neave TV videos"
git push origin main
```

Los diez MP4 de tu ZIP pesan entre aproximadamente 0,5 MB y 27,1 MB cada uno. GitHub limita las cargas desde el navegador a 25 MiB por archivo, pero permite archivos de hasta 100 MiB mediante Git desde la terminal. No agregues `videos.zip` al commit; el ZIP está ignorado y solo sirve para trasladar los archivos al Codespace.

## Agregar videos manualmente

También podés copiar archivos directamente a `videos/`. No necesitás nombres especiales ni editar el HTML. El nombre del archivo se muestra exactamente como está escrito, incluida la extensión.

Formatos detectados: `.mp4`, `.m4v`, `.webm`, `.ogv` y `.ogg`. Para máxima compatibilidad se recomienda MP4 con video H.264 y audio AAC, o WebM con VP8/VP9.

Después de agregar, borrar o renombrar videos, detené el servidor con `Ctrl+C` y volvé a ejecutar `./start.sh`. El script genera `videos.json` automáticamente.

## Descargar videos desde enlaces directos autorizados

Además de copiar archivos a `videos/`, podés automatizar descargas desde enlaces HTTPS directos a archivos multimedia. Editá `videos-downloads.txt` con este formato:

```text
Nombre exacto.mp4|https://servidor.example/descargas/video.mp4
Otro video.webm|https://servidor.example/descargas/otro-video.webm
```

Los enlaces `youtube.com/watch` y `youtube.com/shorts` son páginas de reproducción, no URLs directas a archivos. Los nueve enlaces originales y sus títulos están en `youtube-links.txt`; el actualizador de títulos consulta metadatos públicos, pero no descarga el video. Para tener esos videos localmente, usá los archivos originales que te proporcionaron sus titulares o enlaces directos autorizados de descarga.

## Controles

### Pantalla principal
- Un clic en la pantalla cambia a otro canal aleatorio.
- No hay controles nativos ni interfaz de YouTube.
- Los videos locales se reproducen desde archivos de `videos/`. El reproductor conserva el formato vertical u horizontal original (`object-fit: contain`): no recorta ni estira la imagen.

### Control remoto

La pestaña **REMOTE** abre un panel estilo reproductor de video con:
- Barra de progreso compatible con mouse, pantalla táctil y teclado. El servidor HTTP admite rangos de bytes y el reproductor espera a que termine cada búsqueda (`seeked`) antes de sincronizar la barra.
- Tiempo transcurrido y duración.
- Reproducir y pausar.
- Volver al inicio.
- Activar/desactivar loop.
- Volumen y silencio.
- Velocidad de reproducción (0.5× a 2×).
- Canal anterior y siguiente.
- Lista desplegable con todos los videos locales, mostrando el nombre exacto de cada archivo.

La lista de videos aparece únicamente cuando abrís el control remoto. La pestaña cerrada usa un ícono de mando a distancia.

## Cambio automático de canal

Por defecto, cuando un video termina, Neave TV selecciona y reproduce automáticamente otro canal. Si solo hay un video local, vuelve a reproducirlo para evitar que la pantalla quede detenida. La opción **LOOP** del control remoto permite repetir el mismo video; está desactivada por defecto.
## Ejecutar en GitHub Codespaces

1. Detené cualquier servidor anterior con `Ctrl+C`.
2. Actualizá los cambios: `git pull --ff-only origin main`.
3. Ejecutá `chmod +x start.sh && ./start.sh`.
4. Abrí **PORTS / PUERTOS**, puerto `8000`, y pulsá **Open in Browser**.

`start.sh` inicia `server.py`, no el servidor simple `python -m http.server`. El servidor propio responde a solicitudes de video con `206 Partial Content`, `Content-Range` y `Accept-Ranges: bytes`. Esto permite que el navegador solicite solamente los fragmentos necesarios cuando adelantás o retrocedés en un MP4/WebM grande.
