#!/usr/bin/env python3
"""Bundle only project-owned videos/ files into the Android APK assets."""

from pathlib import Path
import shutil

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "videos"
DESTINATION = ROOT / "android" / "app" / "src" / "main" / "assets" / "videos"
SUPPORTED = {".mp4", ".m4v", ".webm", ".ogv", ".ogg"}


def main() -> None:
    files = sorted(
        path for path in SOURCE.rglob("*")
        if path.is_file() and path.suffix.lower() in SUPPORTED
        and not path.name.startswith(".")
    )
    if not files:
        raise SystemExit(
            "No hay videos incorporados en la carpeta videos/. "
            "Agregá allí los archivos que deben quedar dentro del APK y volvé a compilar."
        )

    if DESTINATION.exists():
        shutil.rmtree(DESTINATION)
    DESTINATION.mkdir(parents=True, exist_ok=True)

    total_bytes = 0
    for source in files:
        relative = source.relative_to(SOURCE)
        destination = DESTINATION / relative
        destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(source, destination)
        total_bytes += source.stat().st_size
        print(f"✓ Incluido: {relative.as_posix()}")

    print(
        f"Biblioteca Android preparada: {len(files)} video(s), "
        f"{total_bytes / (1024 * 1024):.1f} MiB."
    )
    print("No se incorporan archivos ajenos a la carpeta raíz videos/.")


if __name__ == "__main__":
    main()
