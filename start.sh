#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

# Descarga una sola vez los videos si todavía no están en la carpeta local.
bash ./download-videos.sh

echo
echo "NEAVE TV disponible en http://localhost:8000"
echo "Abrí PORTS > 8000 > Open in Browser en GitHub Codespaces."
python3 -m http.server 8000 --bind 0.0.0.0
