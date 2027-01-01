#!/usr/bin/env python3
"""Prepare the Redink TV Windows ICO at the 256x256 minimum required by electron-builder."""

from pathlib import Path
from PIL import Image, ImageOps

ICON_PATH = Path(__file__).resolve().with_name("redink-icon.ico")
SIZE = 256


def main() -> None:
    if not ICON_PATH.is_file():
        raise FileNotFoundError(f"No se encontró el icono: {ICON_PATH}")

    with Image.open(ICON_PATH) as source:
        image = source.convert("RGBA")
        # Preserve the complete artwork and its proportions; do not crop characters.
        image = ImageOps.contain(image, (SIZE, SIZE), method=Image.Resampling.LANCZOS)

    canvas = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 255))
    x = (SIZE - image.width) // 2
    y = (SIZE - image.height) // 2
    canvas.alpha_composite(image, (x, y))
    canvas.save(ICON_PATH, format="ICO", sizes=[(SIZE, SIZE)])

    with Image.open(ICON_PATH) as check:
        if check.size != (SIZE, SIZE):
            raise RuntimeError(f"El icono quedó en {check.size}, no en {(SIZE, SIZE)}")

    print(f"Icono de Windows preparado: {ICON_PATH.name} ({SIZE}x{SIZE})")


if __name__ == "__main__":
    main()
