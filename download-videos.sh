#!/usr/bin/env bash
set -u

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
VIDEO_DIR="$ROOT/videos"
LIST="$ROOT/videos-downloads.txt"

mkdir -p "$VIDEO_DIR"

if [[ ! -f "$LIST" ]]; then
  echo "No existe videos-downloads.txt; no hay descargas configuradas."
  exit 0
fi

downloaded=0
skipped=0
failed=0
configured=0

while IFS='|' read -r filename url || [[ -n "${filename:-}${url:-}" ]]; do
  filename="${filename//$'\r'/}"
  url="${url//$'\r'/}"

  # Ignorar líneas vacías y comentarios.
  [[ -z "${filename//[[:space:]]/}" ]] && continue
  [[ "$filename" =~ ^[[:space:]]*# ]] && continue

  # Quitar espacios accidentales al principio/final.
  filename="$(printf '%s' "$filename" | sed 's/^[[:space:]]*//;s/[[:space:]]*$//')"
  url="$(printf '%s' "$url" | sed 's/^[[:space:]]*//;s/[[:space:]]*$//')"
  [[ -z "$url" ]] && { echo "Omitido: falta URL para '$filename'."; failed=$((failed + 1)); continue; }

  configured=$((configured + 1))

  # YouTube watch/Shorts son páginas de reproducción, no archivos multimedia directos.
  host="$(printf '%s' "$url" | sed -E 's#^https?://([^/]+).*#\1#' | tr '[:upper:]' '[:lower:]')"
  case "$host" in
    youtube.com|www.youtube.com|m.youtube.com|youtu.be|www.youtu.be)
      echo "No descargado: '$filename' apunta a una página de YouTube, no a un archivo directo."
      echo "Pedí al titular el MP4/WebM original o una URL directa autorizada."
      failed=$((failed + 1))
      continue
      ;;
  esac

  # Aceptar solo HTTPS y nombres simples dentro de videos/.
  if [[ "$url" != https://* ]]; then
    echo "No descargado: la URL de '$filename' debe comenzar con https://."
    failed=$((failed + 1))
    continue
  fi
  if [[ "$filename" == */* || "$filename" == *\\* || "$filename" == "." || "$filename" == ".." ]]; then
    echo "No descargado: nombre de archivo no válido: '$filename'."
    failed=$((failed + 1))
    continue
  fi

  extension="${filename##*.}"
  extension="$(printf '%s' "$extension" | tr '[:upper:]' '[:lower:]')"
  case "$extension" in
    mp4|m4v|webm|ogv|ogg|avi) ;;
    *)
      echo "No descargado: formato no admitido en '$filename'. Usá MP4, M4V, WebM, OGV u OGG."
      failed=$((failed + 1))
      continue
      ;;
  esac

  destination="$VIDEO_DIR/$filename"
  temporary="$destination.part"

  if [[ -s "$destination" ]]; then
    echo "Ya existe; se conserva: $filename"
    skipped=$((skipped + 1))
    continue
  fi

  rm -f "$temporary"
  echo "Descargando $filename ..."
  if ! curl --fail --location --show-error --retry 3 --retry-delay 2 \
      --connect-timeout 20 --output "$temporary" "$url"; then
    echo "Error de descarga: $filename"
    rm -f "$temporary"
    failed=$((failed + 1))
    continue
  fi

  if [[ ! -s "$temporary" ]]; then
    echo "Descarga vacía: $filename"
    rm -f "$temporary"
    failed=$((failed + 1))
    continue
  fi

  # Rechazar páginas HTML de error guardadas por algunos servidores como si fueran videos.
  if command -v file >/dev/null 2>&1; then
    mime="$(file --brief --mime-type "$temporary" 2>/dev/null || true)"
    case "$mime" in
      text/html|application/xhtml+xml)
        echo "El servidor entregó una página HTML, no un video: $filename"
        rm -f "$temporary"
        failed=$((failed + 1))
        continue
        ;;
    esac
  fi

  mv "$temporary" "$destination"
  size="$(du -h "$destination" | awk '{print $1}')"
  echo "✓ Guardado: videos/$filename ($size)"
  downloaded=$((downloaded + 1))
done < "$LIST"

echo
echo "Resumen de descargas directas: $downloaded descargado(s), $skipped existente(s), $failed con problema."
if [[ "$configured" -eq 0 ]]; then
  echo "No hay enlaces directos configurados en videos-downloads.txt."
  echo "Los enlaces de youtube-links.txt son referencias de reproducción y no se descargan a videos/."
fi

# No detener el servidor si algún enlace individual falla: generate-playlist.py
# podrá crear la lista con los archivos que sí existan.
exit 0
