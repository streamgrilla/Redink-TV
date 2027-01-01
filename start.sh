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
bash ./download-videos.sh

# Convierte AVI a MP4 si hay FFmpeg disponible; conserva los originales y la orientación.
python3 ./prepare-videos.py

# Descubre los videos locales disponibles y genera el selector del control remoto.
python3 ./generate-playlist.py

printf '\nNEAVE TV disponible en http://localhost:8000\n'
printf 'Abrí PORTS > 8000 > Open in Browser en GitHub Codespaces.\n'
printf 'Este servidor admite HTTP Range (206), necesario para saltar de posición en videos grandes.\n\n'
python3 ./server.py --host 0.0.0.0 --port 8000
