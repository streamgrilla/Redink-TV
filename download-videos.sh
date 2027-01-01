#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p videos

fetch_video() {
  local filename="$1"
  local url="$2"
  local path="videos/$filename"

  if [[ -s "$path" ]]; then
    echo "✓ Ya existe: $path"
    return
  fi

  echo "Descargando $filename ..."
  local tmp="$path.part"
  rm -f "$tmp"
  if command -v curl >/dev/null 2>&1; then
    curl --fail --location --retry 3 --retry-delay 2 --output "$tmp" "$url"
  elif command -v wget >/dev/null 2>&1; then
    wget --tries=3 --output-document="$tmp" "$url"
  else
    echo "Error: necesitás curl o wget para descargar los videos." >&2
    exit 1
  fi

  if [[ ! -s "$tmp" ]]; then
    echo "Error: la descarga de $filename quedó vacía." >&2
    rm -f "$tmp"
    exit 1
  fi
  mv "$tmp" "$path"
  echo "✓ Guardado: $path ($(du -h "$path" | cut -f1))"
}

# Archivos WebM con licencias Creative Commons indicadas en CREDITOS.md.
fetch_video "big-buck-bunny.webm" "https://upload.wikimedia.org/wikipedia/commons/3/37/Big_Buck_Bunny_with_VTT_acid_test.webm"
fetch_video "wing-it.webm" "https://upload.wikimedia.org/wikipedia/commons/3/38/WING_IT%21_-_Blender_Open_Movie-full_movie.webm"
fetch_video "not-broken.webm" "https://upload.wikimedia.org/wikipedia/commons/d/d7/Commons_challenge.webm"
fetch_video "stop-motion-2011.webm" "https://upload.wikimedia.org/wikipedia/commons/3/3c/Stop_Motion_--_2011_%285_days_of_work%29.webm"
fetch_video "mural-stopmotion.webm" "https://upload.wikimedia.org/wikipedia/commons/4/43/Mural-stopmotion.webm"

# Descargas opcionales desde enlaces directos a archivos multimedia autorizados.
# Formato de videos-downloads.txt: nombre-del-archivo.mp4|https://servidor/ruta/archivo.mp4
manifest="videos-downloads.txt"
if [[ -f "$manifest" ]]; then
  echo
  echo "Revisando enlaces directos de $manifest ..."
  while IFS='|' read -r filename url extra || [[ -n "${filename:-}${url:-}${extra:-}" ]]; do
    filename="${filename:-}"
    url="${url:-}"
    [[ -z "$filename" || "$filename" == \#* ]] && continue
    if [[ -n "${extra:-}" || "$filename" == */* || "$filename" == *\\* || "$filename" == *".."* ]]; then
      echo "Omitido: nombre inválido en $manifest: $filename" >&2
      continue
    fi
    case "${filename##*.}" in
      mp4|MP4|m4v|M4V|webm|WEBM|ogv|OGV|ogg|OGG) ;;
      *) echo "Omitido: extensión no admitida para $filename" >&2; continue ;;
    esac
    if [[ "$url" != https://* && "$url" != http://* ]]; then
      echo "Omitido: se necesita un enlace HTTP(S) directo para $filename" >&2
      continue
    fi
    fetch_video "$filename" "$url"
  done < "$manifest"
fi

echo
echo "Videos locales preparados en: $(pwd)/videos"
