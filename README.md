# NEAVE TV — HTML local

Recreación de la experiencia clásica: el video ocupa toda la ventana, se reproduce desde archivos locales y un clic sobre la pantalla cambia a otro canal aleatorio.

## Discord Rich Presence

La versión de escritorio puede mostrar Rich Presence en Discord mientras se reproduce un video:
- **Actividad/título:** Redink TV - Redink Rewind 2026.
- **Video:** nombre del archivo actual.
- **Tiempo de reproducción:** reloj de tiempo transcurrido mientras reproduce.
- **Duración:** duración total del video; al pausar se muestra el tiempo actual y el total.

Discord debe estar abierto en la misma computadora. No se necesita un bot ni un token: sólo el **Application ID** de una aplicación creada en Discord Developer Portal.

En el primer inicio, Redink TV crea `discord-rpc.json` en la carpeta de datos de usuario de la aplicación. Abrí ese archivo y completá:
```json
{
  "clientId": "TU_DISCORD_APPLICATION_ID"
}
```
Cerrá y volvé a abrir Redink TV. También se puede proporcionar mediante la variable de entorno `REDINK_DISCORD_CLIENT_ID`. El identificador es público; nunca coloques un bot token en este archivo.

Si el ID no está configurado o Discord está cerrado, el reproductor sigue funcionando normalmente y la integración vuelve a intentar conectarse automáticamente.

## Restaurar automáticamente la biblioteca desde GitHub Releases

La biblioteca de videos está publicada en la Release \`neave-videos-2027-01\` como 196 volúmenes RAR (\`datafiles.part001.rar\` a \`datafiles.part196.rar\`). El tamaño total publicado es de aproximadamente 4,92 GB.

No hay que subir estos archivos al historial Git ni unirlos manualmente con \`cat\`: son volúmenes de un único archivo RAR multipartes. El programa 7-Zip abre el primer volumen y utiliza automáticamente los demás.

El proyecto ahora restaura la biblioteca antes de iniciar o compilar:

- En GitHub Codespaces: \`chmod +x start.sh && ./start.sh\`.
- En escritorio: \`npm start\`.
- Para compilar Windows: instalá Pillow con `python -m pip install Pillow` y ejecutá `npm run dist:win`. \`npm run dist:win\`.
- En GitHub Actions: el workflow **Build NEAVE TV for Windows** realiza la restauración antes de preparar los ejecutables.

\`restore-release-videos.py\` consulta la Release pública, descarga los volúmenes que falten, verifica tamaño y SHA-256 y extrae los videos en \`videos/\`. También admite que el RAR contenga un ZIP interno. Los archivos temporales quedan en \`.cache/\`, que está excluida de Git. Después de una extracción correcta se eliminan los volúmenes temporales y se crea una marca para no descargar nuevamente la biblioteca en ese mismo entorno.

La primera ejecución necesita conexión a Internet y espacio libre para descargar aproximadamente 4,92 GB y extraer los videos. En Linux/Codespaces, el script instala 7-Zip y el complemento RAR si no están disponibles. En Windows Actions se instala 7-Zip mediante el workflow.

Si la Release está incompleta o falla una descarga, el proceso se detiene con un error claro y conserva los archivos temporales válidos para poder reintentar. La biblioteca está alojada en una Release pública, por lo que sus archivos son públicos.

## Importar un ZIP local adicional

También podés importar un archivo propio llamado exactamente \`videos.zip\` colocándolo en la raíz del proyecto, al mismo nivel que \`start.sh\`. Al iniciar, \`import-videos.py\` extrae los formatos compatibles a \`videos/\`. El ZIP está incluido en \`.gitignore\` y no se añade accidentalmente al repositorio.

## Videos grandes: usar Releases, no commits Git

No agregues los videos grandes con \`git add videos/\` ni intentes subir un ZIP de varios gigabytes desde el formulario del repositorio. La biblioteca principal se conserva como adjuntos de GitHub Releases y se recupera mediante \`restore-release-videos.py\`. Los archivos pequeños del proyecto sí continúan versionándose normalmente.

## Agregar videos manualmente

También podés copiar archivos directamente a \`videos/\`. No necesitás nombres especiales ni editar el HTML. El nombre del archivo se muestra exactamente como está escrito, incluida la extensión.

Formatos detectados: \`.mp4\`, \`.m4v\`, \`.webm\`, \`.ogv\` y \`.ogg\`. Para máxima compatibilidad se recomienda MP4 con video H.264 y audio AAC, o WebM con VP8/VP9.

El convertidor AVI y el generador de playlist recorren también todas las subcarpetas de `videos/`. Las rutas relativas se conservan en `videos.json`, por lo que no hace falta mover manualmente los archivos al directorio raíz.

Después de agregar, borrar o renombrar videos, detené el servidor con \`Ctrl+C\` y volvé a ejecutar \`./start.sh\`. El script genera \`videos.json\` automáticamente.

## Descargar videos desde enlaces directos autorizados

Además de copiar archivos a \`videos/\`, podés automatizar descargas desde enlaces HTTPS directos a archivos multimedia. Editá \`videos-downloads.txt\` con este formato:

\`\`\`text
Nombre exacto.mp4|https://servidor.example/descargas/video.mp4
Otro video.webm|https://servidor.example/descargas/otro-video.webm
\`\`\`

Los enlaces \`youtube.com/watch\` y \`youtube.com/shorts\` son páginas de reproducción, no URLs directas a archivos. Los nueve enlaces originales y sus títulos están en \`youtube-links.txt\`; el actualizador de títulos consulta metadatos públicos, pero no descarga el video. Para tener esos videos localmente, usá los archivos originales que te proporcionaron sus titulares o enlaces directos autorizados de descarga.

## Controles

### Pantalla principal
- Un clic en la pantalla cambia a otro canal aleatorio.
- No hay controles nativos ni interfaz de YouTube.
- Los videos locales se reproducen desde archivos de \`videos/\`. El reproductor conserva el formato vertical u horizontal (\`object-fit: contain\`): no recorta ni estira la imagen.

### Control remoto

La pestaña **REMOTE** abre un panel estilo reproductor de video con:
- Barra de progreso compatible con mouse, pantalla táctil y teclado. El servidor HTTP admite rangos de bytes y el reproductor espera a que termine cada búsqueda (\`seeked\`) antes de sincronizar la barra.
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

1. Detené cualquier servidor anterior con \`Ctrl+C\`.
2. Actualizá los cambios: \`git pull --ff-only origin main\`.
3. Ejecutá \`chmod +x start.sh && ./start.sh\`. En la primera ejecución se restaurará la biblioteca de la Release y se generará \`videos.json\`.
4. Abrí **PORTS / PUERTOS**, puerto \`8000\`, y pulsá **Open in Browser**.

\`start.sh\` inicia \`server.py\`, no el servidor simple \`python -m http.server\`. El servidor propio responde a solicitudes de video con \`206 Partial Content\`, \`Content-Range\` y \`Accept-Ranges: bytes\`. Esto permite que el navegador solicite solamente los fragmentos necesarios cuando adelantás o retrocedés en un MP4/WebM grande.

## Videos AVI

Podés incluir archivos \`.avi\` dentro de \`videos.zip\` o copiarlos directamente a \`videos/\`. El importador ZIP reconoce AVI. Como Chromium/Electron no garantiza la reproducción directa del contenedor AVI, el proyecto los convierte a MP4 H.264/AAC con FFmpeg antes de generar la lista de canales. La conversión mantiene la orientación vertical u horizontal y no recorta la imagen; los AVI originales se conservan.

En Codespaces, `prepare-videos.py` detecta los AVI y, si FFmpeg no está instalado, intenta instalarlo automáticamente mediante apt. Después convierte cada AVI a MP4 H.264/AAC sin recortar ni estirar la imagen. Si una pista de audio impide la conversión, vuelve a intentarlo sin audio para conservar el video. En Windows Actions, el workflow instala FFmpeg antes de preparar la biblioteca. Los AVI originales siempre se conservan y los MP4 resultantes son los que se reproducen y se incluyen en la aplicación.

## Aplicación de escritorio para Windows

Nombre de la aplicación: **Redink TV - Redink Rewind 2026**. El icono de Windows utiliza la imagen de marca incluida como `redink-icon.ico`.

El proyecto también puede empaquetarse como aplicación de escritorio Electron:

- \`npm start\`: restaura/prepara la biblioteca y abre la aplicación de escritorio durante el desarrollo.
- \`npm run dist:win\`: restaura/prepara la biblioteca y genera únicamente el instalador NSIS x64.
- La ventana carga la misma interfaz HTML y sirve los videos locales con soporte de rangos HTTP, para que la barra de progreso pueda saltar dentro de archivos grandes.
- Los videos se incluyen como recursos externos a ASAR, junto a la aplicación.

Para compilar desde GitHub Codespaces:
1. Ejecutá \`npm install\`.
2. Usá \`npm start\` para probar la aplicación de escritorio en un entorno gráfico compatible; el Codespace web no siempre puede mostrar ventanas Electron.
3. Para obtener los ejecutables Windows, abrí la pestaña **Actions**, elegí **Build NEAVE TV for Windows**, pulsá **Run workflow** y descargá el artefacto \`NEAVE-TV-Windows\` al finalizar.

El workflow compila en una máquina Windows de GitHub Actions. No hace falta intentar generar un \`.exe\` desde el Linux del Codespace.
