#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
echo "NEAVE TV disponible en http://localhost:8000"
python3 -m http.server 8000 --bind 0.0.0.0
