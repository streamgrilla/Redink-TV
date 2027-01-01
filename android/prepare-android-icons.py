#!/usr/bin/env python3
"""Generate Android launcher icons from the project's validated Redink PNG source."""

from base64 import b64decode
from io import BytesIO
from pathlib import Path

from PIL import Image, ImageOps

ROOT = Path(__file__).resolve().parents[1]
ANDROID_RES = ROOT / "android" / "app" / "src" / "main" / "res"
SOURCE = ROOT / "redink-icon-source.png.b64"
DENSITIES = {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}


def main() -> None:
    if not SOURCE.is_file():
        raise FileNotFoundError(f"No se encontró el PNG de marca: {SOURCE}")

    data = b64decode(SOURCE.read_text(encoding="ascii").strip(), validate=True)
    with Image.open(BytesIO(data)) as original:
        original.load()
        if original.format != "PNG" or original.size != (256, 256):
            raise ValueError("El PNG de marca debe ser válido y medir 256x256.")
        source = original.convert("RGBA")

    for directory, size in DENSITIES.items():
        destination = ANDROID_RES / directory
        destination.mkdir(parents=True, exist_ok=True)
        icon = ImageOps.fit(source, (size, size), method=Image.Resampling.LANCZOS)
        icon.save(destination / "ic_launcher.png", optimize=True)
        icon.save(destination / "ic_launcher_round.png", optimize=True)

    foreground_dir = ANDROID_RES / "drawable-nodpi"
    foreground_dir.mkdir(parents=True, exist_ok=True)
    source.resize((432, 432), Image.Resampling.LANCZOS).save(
        foreground_dir / "ic_launcher_foreground.png", optimize=True
    )

    adaptive_dir = ANDROID_RES / "mipmap-anydpi-v26"
    adaptive_dir.mkdir(parents=True, exist_ok=True)
    adaptive = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@android:color/black" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
"""
    (adaptive_dir / "ic_launcher.xml").write_text(adaptive, encoding="utf-8")
    (adaptive_dir / "ic_launcher_round.xml").write_text(adaptive, encoding="utf-8")
    print("Iconos Android generados desde la imagen de Redink Rewind 2026.")


if __name__ == "__main__":
    main()
