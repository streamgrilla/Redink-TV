#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

# Si el usuario subió videos.zip a la raíz de Codespaces, importar sus MP4/WebM
# a videos/ conservando sus nombres originales.
python3 ./import-videos.py

# Actualiza los títulos públicos de los nueve enlaces de YouTube (no descarga los videos).
# La consulta es opcional: si no hay conexión o algún video no permite metadatos, el inicio continúa.
echo "Actualizando títulos de los enlaces de YouTube ..."
python3 ./update-youtube-titles.py || echo "Aviso: no se pudieron actualizar todos los títulos."

# Descarga solamente archivos multimedia desde URLs HTTPS directas configuradas en videos-downloads.txt.
# Las páginas youtube.com/watch y youtube.com/shorts no son archivos MP4/WebM directos.
bash ./download-videos.sh

# Descubre los videos locales disponibles y genera el selector del control remoto.
python3 ./generate-playlist.py

printf '\nNEAVE TV disponible en http://localhost:8000\n'
printf 'Abrí PORTS > 8000 > Open in Browser en GitHub Codespaces.\n'
printf 'Para agregar videos: copiá archivos a videos/ o subí videos.zip a la raíz del proyecto.\n\n'
python3 -m http.server 8000 --bind 0.0.0.0
