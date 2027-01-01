#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

# Actualiza los títulos públicos de los nueve enlaces de YouTube (no descarga los videos).
# La consulta es opcional: si no hay conexión o algún video no permite metadatos, el inicio continúa.
echo "Actualizando títulos de los enlaces de YouTube ..."
python3 ./update-youtube-titles.py || echo "Aviso: no se pudieron actualizar todos los títulos."

# Descarga los videos de muestra sólo si aún no están presentes.
bash ./download-videos.sh

# Descubre también los videos que el usuario haya añadido con cualquier nombre.
python3 ./generate-playlist.py

printf '\nNEAVE TV disponible en http://localhost:8000\n'
printf 'Abrí PORTS > 8000 > Open in Browser en GitHub Codespaces.\n'
printf 'Para agregar videos: copialos a videos/ y volvé a ejecutar ./start.sh.\n\n'
python3 -m http.server 8000 --bind 0.0.0.0
