# NEAVE TV — HTML local

Recreación sencilla de la experiencia clásica de Neave TV: el video ocupa toda la ventana, se reproduce desde archivos locales y un clic sobre la imagen cambia a otro canal aleatorio.

## Qué hace

- Reproduce archivos `.webm` desde `videos/` dentro del mismo proyecto.
- Un clic sobre la imagen cambia a otro video al azar.
- El canal permanece reproduciéndose en bucle hasta que el usuario lo cambia.
- No hay barra de progreso, botones de pausa, volumen, YouTube ni reproductores embebidos.
- Hay una pestaña pequeña **REMOTE** en una esquina. Al abrirla aparecen los botones de canal anterior/siguiente y los créditos.
- El primer arranque reproduce el video en silencio por las restricciones de autoplay del navegador. Al hacer clic para cambiar de canal, se habilita el audio.

## Probar en GitHub Codespaces

1. Colocá esta carpeta en el repositorio.
2. Abrí Codespaces en ese repositorio.
3. En la terminal, desde esta carpeta, ejecutá:

   ```bash
   ./start.sh
   ```

4. En el primer inicio, `start.sh` descarga los videos autorizados a `videos/`. Son aproximadamente 119 MB en total. Las ejecuciones siguientes omiten los archivos que ya existan.
5. Abrí **PORTS / PUERTOS**, buscá el puerto `8000` y pulsá **Open in Browser**.

Si preferís descargar los videos por separado, ejecutá `bash ./download-videos.sh` antes de iniciar el servidor.

## Videos locales

Los videos se almacenan en `videos/` y el HTML usa rutas relativas como `videos/big-buck-bunny.webm`. Una vez descargados, la reproducción no depende de YouTube ni de otros servicios de streaming. El servidor local de Codespaces entrega esos archivos como contenido del propio sitio.

Los créditos y las licencias están en `CREDITOS.md` y también aparecen dentro del control remoto.
