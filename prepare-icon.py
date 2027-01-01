#!/usr/bin/env python3
"""Rebuild the Windows ICO from the clean, committed PNG source."""

from base64 import b64decode
from io import BytesIO
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent
SOURCE_B64 = ROOT / "redink-icon-source.png.b64"
ICON_PATH = ROOT / "redink-icon.ico"
REQUIRED_SIZE = (256, 256)
ICON_SIZES = [(256, 256), (128, 128), (64, 64), (48, 48), (32, 32), (16, 16)]


def main() -> None:
    if not SOURCE_B64.is_file():
        raise FileNotFoundError(f"No se encontró el PNG fuente: {SOURCE_B64}")

    encoded = SOURCE_B64.read_text(encoding="ascii").strip()
    try:
        png_bytes = b64decode(encoded, validate=True)
    except Exception as exc:
        raise ValueError("El archivo fuente base64 del icono está dañado.") from exc

    with Image.open(BytesIO(png_bytes)) as source:
        source.load()
        if source.format != "PNG":
            raise ValueError(f"El icono fuente debe ser PNG; se recibió {source.format}.")
        if source.size != REQUIRED_SIZE:
            raise ValueError(
                f"El PNG fuente debe medir {REQUIRED_SIZE[0]}x{REQUIRED_SIZE[1]}; "
                f"se recibió {source.width}x{source.height}."
            )
        image = source.convert("RGBA")

    image.save(ICON_PATH, format="ICO", sizes=ICON_SIZES)

    # Reopen and decode the largest embedded frame to catch a broken ICO immediately.
    with Image.open(ICON_PATH) as check:
        sizes = check.ico.sizes()
        if REQUIRED_SIZE not in sizes:
            raise RuntimeError(
                f"El ICO no contiene el tamaño requerido {REQUIRED_SIZE}; tamaños: {sorted(sizes)}"
            )
        check.ico.getimage(REQUIRED_SIZE).load()

    print(
        f"Icono reconstruido correctamente: {ICON_PATH.name}; "
        f"256x256 incluido; resoluciones: {sorted(sizes)}"
    )


if __name__ == "__main__":
    main()
