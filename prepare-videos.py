#!/usr/bin/env python3
"""Convert AVI files in videos/ to Chromium-compatible MP4 without cropping."""
from __future__ import annotations

import shutil
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent
VIDEO_DIR = ROOT / "videos"


def main() -> int:
    VIDEO_DIR.mkdir(parents=True, exist_ok=True)
    avi_files = sorted(
        (p for p in VIDEO_DIR.iterdir() if p.is_file() and p.suffix.lower() == ".avi"),
        key=lambda p: p.name.casefold(),
    )
    if not avi_files:
        print("No hay archivos AVI para convertir.")
        return 0

    ffmpeg = shutil.which("ffmpeg")
    if not ffmpeg:
        print(f"Se encontraron {len(avi_files)} AVI, pero FFmpeg no está instalado.")
        print("Instalá FFmpeg y volvé a ejecutar ./start.sh; los AVI originales se conservaron.")
        return 0

    converted = 0
    failed = 0
    for source in avi_files:
        destination = source.with_suffix(".mp4")
        temporary = VIDEO_DIR / f".{source.stem}.converting.mp4"

        if destination.exists() and destination.stat().st_size > 0:
            print(f"MP4 ya existe; se conserva: {destination.name}")
            continue

        temporary.unlink(missing_ok=True)
        print(f"Convirtiendo {source.name} a {destination.name} ...")
        command = [
            ffmpeg, "-nostdin", "-hide_banner", "-loglevel", "error", "-y",
            "-i", str(source),
            "-map", "0:v:0", "-map", "0:a?",
            "-c:v", "libx264", "-preset", "fast", "-crf", "21",
            "-pix_fmt", "yuv420p",
            "-vf", "scale=trunc(iw/2)*2:trunc(ih/2)*2",
            "-c:a", "aac", "-b:a", "160k",
            "-movflags", "+faststart",
            str(temporary),
        ]

        result = subprocess.run(command, capture_output=True, text=True)
        if result.returncode != 0 or not temporary.exists() or temporary.stat().st_size == 0:
            print(f"Error al convertir {source.name}:")
            print((result.stderr or "FFmpeg no produjo un archivo válido.")[-1800:])
            temporary.unlink(missing_ok=True)
            failed += 1
            continue

        temporary.replace(destination)
        print(f"✓ Convertido: {destination.name} ({destination.stat().st_size / (1024 * 1024):.1f} MiB)")
        converted += 1

    print(f"\nPreparación AVI: {converted} convertido(s), {failed} con error.")
    return 0 if failed == 0 else 1


if __name__ == "__main__":
    raise SystemExit(main())
