#!/usr/bin/env python3
"""Import the user's videos.zip into ./videos without changing their filenames."""
from __future__ import annotations

import shutil
import sys
import zipfile
from pathlib import Path, PurePosixPath

ROOT = Path(__file__).resolve().parent
ARCHIVE = ROOT / "videos.zip"
VIDEO_DIR = ROOT / "videos"
SUPPORTED = {".mp4", ".m4v", ".webm", ".ogv", ".ogg", ".avi"}


def main() -> int:
    if not ARCHIVE.is_file():
        print("No se encontró videos.zip en la raíz del proyecto; se omite la importación.")
        return 0

    VIDEO_DIR.mkdir(parents=True, exist_ok=True)

    try:
        with zipfile.ZipFile(ARCHIVE) as archive:
            damaged = archive.testzip()
            if damaged:
                print(f"El ZIP está dañado; primer archivo con error: {damaged}", file=sys.stderr)
                return 1

            imported = 0
            ignored = 0
            for item in archive.infolist():
                if item.is_dir():
                    continue

                member = PurePosixPath(item.filename)
                # Use only the base filename. Never extract arbitrary ZIP paths.
                name = member.name
                if not name or name.startswith(".") or Path(name).suffix.lower() not in SUPPORTED:
                    ignored += 1
                    continue
                if "/" in name or "\\" in name or name in {".", ".."}:
                    ignored += 1
                    continue

                destination = VIDEO_DIR / name
                with archive.open(item, "r") as source, destination.open("wb") as target:
                    shutil.copyfileobj(source, target, length=1024 * 1024)

                size_mb = destination.stat().st_size / (1024 * 1024)
                print(f"✓ Importado: videos/{name} ({size_mb:.1f} MiB)")
                imported += 1

        print(f"\nImportación terminada: {imported} video(s), {ignored} archivo(s) ignorado(s).")
        if imported == 0:
            print("No se encontraron MP4, M4V, WebM, OGV, OGG o AVI dentro de videos.zip.")
            return 1
        return 0
    except (OSError, zipfile.BadZipFile, RuntimeError) as exc:
        print(f"No se pudo importar videos.zip: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
