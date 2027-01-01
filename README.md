# NEAVE TV — HTML local

Recreación de la experiencia clásica: el video ocupa toda la ventana, se reproduce desde archivos locales y un clic sobre la pantalla cambia a otro canal aleatorio.

## Agregar tus propios videos

No necesitás nombres especiales ni editar el HTML. Copiá tus archivos a la carpeta `videos/`. El nombre del archivo se muestra exactamente como está escrito en la carpeta, incluida la extensión:

- `vacaciones.mp4` → canal “vacaciones.mp4”
- `Mi video.webm` → canal “Mi video.webm”
- `concierto-2025.mp4` → canal “concierto-2025.mp4”

Formatos detectados: `.mp4`, `.m4v`, `.webm`, `.ogv` y `.ogg`. Para máxima compatibilidad se recomienda MP4 con video H.264 y audio AAC, o WebM con VP8/VP9.

Después de agregar, borrar o renombrar videos, detené el servidor con `Ctrl+C` y volvé a ejecutar `./start.sh`. El script genera `videos.json` automáticamente e incluye cualquier archivo compatible dentro de `videos/`.

> Por seguridad, una web no puede explorar automáticamente las carpetas de tu computadora. Los videos deben copiarse a `videos/` dentro del proyecto. Si querés que formen parte de una futura versión `.exe`, incluí también esos archivos al empaquetar.

## Controles

### Pantalla principal
- Un clic en la pantalla cambia a otro canal aleatorio.
- No hay controles nativos, barra de progreso ni interfaz de YouTube.
- El video ocupa toda la ventana y se repite al terminar (opción predeterminada).
- Los videos son archivos locales; la reproducción no utiliza iframes ni streaming externo.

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
- Lista desplegable con todos los videos de `videos/`, mostrando el nombre exacto de cada archivo. Elegí uno para reproducirlo directamente, sin pasar por los demás canales.

La lista de videos aparece únicamente cuando abrís el control remoto. La pestaña cerrada usa un ícono ilustrado de mando a distancia; al cerrar el panel vuelve a quedar sólo el video y esa pequeña pestaña.

## Ejecutar en GitHub Codespaces

1. Colocá esta carpeta en el repositorio.
2. Abrí Codespaces en ese repositorio.
3. En la terminal, ejecutá:

   ```bash
   chmod +x start.sh
   ./start.sh
   ```

4. En el primer inicio, `start.sh` descarga los videos de muestra autorizados a `videos/` si no están allí. Esto requiere Internet. Los videos personalizados se quedan en la carpeta.
5. Abrí **PORTS / PUERTOS**, buscá el puerto `8000` y pulsá **Open in Browser**.

Para agregar tus archivos mientras Codespaces está abierto: arrastralos a `videos/` desde el explorador del proyecto. Detené el servidor con `Ctrl+C` y ejecutá otra vez `./start.sh` para actualizar la lista.

## Créditos

Los créditos y licencias de los videos de muestra están en `CREDITOS.md` y dentro del control remoto. Para videos propios, los detalles de atribución pueden añadirse en `generate-playlist.py` si corresponde.
