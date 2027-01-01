#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

# Descarga los videos de muestra sólo si aún no están presentes.
bash ./download-videos.sh

# Descubre también los videos que el usuario haya añadido con cualquier nombre.
python3 ./generate-playlist.py

printf '\nNEAVE TV disponible en http://localhost:8000\n'
printf 'Abrí PORTS > 8000 > Open in Browser en GitHub Codespaces.\n'
printf 'Para agregar videos: copialos a videos/ y volvé a ejecutar ./start.sh.\n\n'
python3 -m http.server 8000 --bind 0.0.0.0
