#!/usr/bin/env python3
"""Copy the canonical Redink TV web interface into Android app assets."""

from pathlib import Path
import shutil

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "index.html"
DESTINATION = ROOT / "android" / "app" / "src" / "main" / "assets" / "index.html"


def main() -> None:
    if not SOURCE.is_file():
        raise FileNotFoundError(f"No se encontró la interfaz web: {SOURCE}")
    DESTINATION.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(SOURCE, DESTINATION)
    print(f"Interfaz Android sincronizada: {DESTINATION.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
