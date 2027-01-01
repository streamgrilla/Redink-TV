#!/usr/bin/env python3
"""Convert AVI files in videos/ to Chromium-compatible MP4 without cropping."""
from __future__ import annotations

import os
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
VIDEO_DIR = ROOT / "videos"


def safe_print(message: str) -> None:
    """Avoid Windows cp1252 console crashes and preserve UTF-8 filenames."""
    try:
        print(message, flush=True)
    except UnicodeEncodeError:
        encoding = getattr(sys.stdout, "encoding", None) or "utf-8"
        safe = message.encode(encoding, errors="replace").decode(encoding, errors="replace")
        print(safe, flush=True)


def ensure_utf8_console() -> None:
    for stream in (sys.stdout, sys.stderr):
        reconfigure = getattr(stream, "reconfigure", None)
        if reconfigure:
            reconfigure(encoding="utf-8", errors="replace")


def install_ffmpeg_linux() -> str | None:
    """Install FFmpeg automatically in Linux Codespaces when apt is available."""
    apt_get = shutil.which("apt-get")
    if not apt_get or not sys.platform.startswith("linux"):
        return None

    prefix: list[str] = []
    if hasattr(os, "geteuid") and os.geteuid() != 0:
        sudo = shutil.which("sudo")
        if not sudo:
            safe_print("No hay sudo disponible para instalar FFmpeg automáticamente.")
            return None
        prefix = [sudo]

    safe_print("FFmpeg no está instalado. Instalándolo automáticamente en Codespaces...")
    update = subprocess.run(prefix + [apt_get, "update"], check=False)
    if update.returncode != 0:
        safe_print("No se pudo actualizar la lista de paquetes de Ubuntu.")
        return None

    install = subprocess.run(
        prefix + [apt_get, "install", "-y", "--no-install-recommends", "ffmpeg"],
        check=False,
    )
    if install.returncode != 0:
        safe_print("No se pudo instalar FFmpeg automáticamente.")
        return None

    return shutil.which("ffmpeg")


def run_ffmpeg(ffmpeg: str, source: Path, temporary: Path, include_audio: bool) -> subprocess.CompletedProcess[str]:
    command = [
        ffmpeg,
        "-nostdin",
        "-hide_banner",
        "-loglevel", "error",
        "-y",
        "-i", str(source),
        "-map", "0:v:0",
        "-sn",
        "-dn",
    ]

    if include_audio:
        command += ["-map", "0:a?"]
    else:
        command += ["-an"]

    command += [
        "-c:v", "libx264",
        "-preset", "veryfast",
        "-crf", "22",
        "-pix_fmt", "yuv420p",
        "-vf", "scale=trunc(iw/2)*2:trunc(ih/2)*2",
    ]

    if include_audio:
        command += ["-c:a", "aac", "-b:a", "128k"]

    command += [
        "-map_metadata", "0",
        "-movflags", "+faststart",
        str(temporary),
    ]

    return subprocess.run(
        command,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )


def main() -> int:
    ensure_utf8_console()
    VIDEO_DIR.mkdir(parents=True, exist_ok=True)

    # Search recursively: extracted media can be in nested folders.
    avi_files = sorted(
        (
            path for path in VIDEO_DIR.rglob("*")
            if path.is_file() and path.suffix.lower() == ".avi"
            and not path.name.startswith(".")
        ),
        key=lambda path: path.relative_to(VIDEO_DIR).as_posix().casefold(),
    )
    if not avi_files:
        safe_print("No hay archivos AVI para convertir.")
        return 0

    ffmpeg = shutil.which("ffmpeg")
    if not ffmpeg:
        ffmpeg = install_ffmpeg_linux()

    if not ffmpeg:
        safe_print(f"Se encontraron {len(avi_files)} AVI, pero FFmpeg no está disponible.")
        if os.name == "nt":
            safe_print("Instalá FFmpeg en Windows y agregalo al PATH; luego volvé a ejecutar npm start.")
        else:
            safe_print("En Codespaces ejecutá: sudo apt-get update && sudo apt-get install -y ffmpeg")
        safe_print("Los AVI originales se conservaron; no se eliminará ni sobrescribirá ningún original.")
        return 1

    converted = 0
    already_valid = 0
    failed = 0

    for source in avi_files:
        destination = source.with_suffix(".mp4")
        temporary = source.with_name(f".{source.stem}.converting.mp4")

        if destination.exists() and destination.stat().st_size > 0:
            safe_print(f"MP4 ya existe; se conserva: {destination.name}")
            already_valid += 1
            continue

        temporary.unlink(missing_ok=True)
        safe_print(f"Convirtiendo {source.name} a {destination.name} ...")

        result = run_ffmpeg(ffmpeg, source, temporary, include_audio=True)

        # Some AVI files contain damaged or unusual audio tracks. Retry video-only
        # so the picture remains usable rather than losing the entire channel.
        if result.returncode != 0 or not temporary.exists() or temporary.stat().st_size == 0:
            details = result.stderr or "FFmpeg no produjo un archivo válido."
            temporary.unlink(missing_ok=True)
            safe_print(f"Primer intento fallido para {source.name}; reintentando sin audio...")
            result = run_ffmpeg(ffmpeg, source, temporary, include_audio=False)
            if result.returncode != 0 or not temporary.exists() or temporary.stat().st_size == 0:
                safe_print(f"Error al convertir {source.name}:")
                safe_print((result.stderr or details)[-4000:])
                temporary.unlink(missing_ok=True)
                failed += 1
                continue
            safe_print(f"Advertencia: {destination.name} se creó sin audio porque falló la pista de sonido.")

        temporary.replace(destination)
        size_mib = destination.stat().st_size / (1024 * 1024)
        safe_print(f"Convertido: {destination.name} ({size_mib:.1f} MiB)")
        converted += 1

    safe_print(
        f"\nPreparación AVI: {converted} convertido(s), "
        f"{already_valid} MP4 existente(s), {failed} con error."
    )

    if failed:
        safe_print("Los AVI originales se conservaron. Revisá los errores anteriores para los archivos fallidos.")
        return 1

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
