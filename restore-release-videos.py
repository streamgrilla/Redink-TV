#!/usr/bin/env python3
"""Download and restore the public multi-volume RAR library from GitHub Releases."""
from __future__ import annotations

import concurrent.futures
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import time
import urllib.error
import urllib.request
import zipfile
from pathlib import Path, PurePosixPath

ROOT = Path(__file__).resolve().parent
VIDEO_DIR = ROOT / "videos"
TAG = "neave-videos-2027-01"
REPOSITORY = "streamgrilla/Redink-TV"
RELEASE_API = f"https://api.github.com/repos/{REPOSITORY}/releases/tags/{TAG}"
CACHE_DIR = ROOT / ".cache" / "neave-media" / TAG
MARKER = CACHE_DIR / "restored.json"
VOLUME_PATTERN = re.compile(r"^datafiles\.part(\d+)\.rar$", re.IGNORECASE)
VIDEO_EXTENSIONS = {".mp4", ".m4v", ".webm", ".ogv", ".ogg", ".avi"}
BUFFER_SIZE = 8 * 1024 * 1024


def log(message: str) -> None:
    print(f"[NEAVE media] {message}", flush=True)


def count_videos() -> int:
    if not VIDEO_DIR.exists():
        return 0
    return sum(
        1 for path in VIDEO_DIR.rglob("*")
        if path.is_file() and path.suffix.lower() in VIDEO_EXTENSIONS
        and not path.name.startswith(".")
    )


def find_7zip() -> str | None:
    for command in ("7z", "7zz", "7za", "7z.exe"):
        found = shutil.which(command)
        if found:
            return found

    if os.name == "nt":
        candidates = [
            Path(os.environ.get("ProgramFiles", r"C:\Program Files")) / "7-Zip" / "7z.exe",
            Path(os.environ.get("ProgramFiles(x86)", r"C:\Program Files (x86)")) / "7-Zip" / "7z.exe",
            Path(os.environ.get("LOCALAPPDATA", "")) / "Programs" / "7-Zip" / "7z.exe",
        ]
        for candidate in candidates:
            if candidate.is_file():
                return str(candidate)
    return None


def install_linux_7zip() -> str | None:
    apt_get = shutil.which("apt-get")
    if not apt_get:
        return None

    prefix: list[str] = []
    if hasattr(os, "geteuid") and os.geteuid() != 0:
        sudo = shutil.which("sudo")
        if not sudo:
            return None
        prefix = [sudo]

    log("Instalando 7-Zip y el soporte RAR en el entorno Linux...")
    update = subprocess.run(prefix + [apt_get, "update"], check=False)
    if update.returncode != 0:
        return None

    package_sets = [
        ["7zip", "7zip-rar"],
        ["p7zip-full", "p7zip-rar"],
    ]
    for packages in package_sets:
        result = subprocess.run(
            prefix + [apt_get, "install", "-y", "--no-install-recommends", *packages],
            check=False,
        )
        if result.returncode == 0:
            found = find_7zip()
            if found:
                return found
    return find_7zip()


def ensure_7zip() -> str:
    found = find_7zip()
    if found:
        return found

    if sys.platform.startswith("linux"):
        found = install_linux_7zip()
        if found:
            return found

    if os.name == "nt":
        winget = shutil.which("winget")
        if winget:
            log("Instalando 7-Zip para poder abrir los volúmenes RAR...")
            subprocess.run(
                [
                    winget, "install", "--id", "7zip.7zip", "--exact",
                    "--silent", "--accept-package-agreements",
                    "--accept-source-agreements",
                ],
                check=False,
            )
            found = find_7zip()
            if found:
                return found

    raise RuntimeError(
        "No se encontró 7-Zip con soporte RAR. En Ubuntu/Codespaces ejecutá "
        "'sudo apt-get update && sudo apt-get install -y 7zip 7zip-rar'."
    )


def fetch_release_assets() -> list[dict]:
    request = urllib.request.Request(
        RELEASE_API,
        headers={
            "User-Agent": "Redink-TV-media-restore",
            "Accept": "application/vnd.github+json",
            "X-GitHub-Api-Version": "2022-11-28",
        },
    )
    try:
        with urllib.request.urlopen(request, timeout=60) as response:
            release = json.load(response)
    except (urllib.error.URLError, urllib.error.HTTPError, TimeoutError) as exc:
        raise RuntimeError(f"No se pudo consultar la Release de GitHub: {exc}") from exc

    if release.get("draft"):
        raise RuntimeError("La Release de videos todavía es un borrador y no se puede descargar.")

    volumes: list[tuple[int, dict]] = []
    for asset in release.get("assets", []):
        match = VOLUME_PATTERN.fullmatch(asset.get("name", ""))
        if match and asset.get("state") == "uploaded":
            volumes.append((int(match.group(1)), asset))

    volumes.sort(key=lambda item: item[0])
    if not volumes:
        return []

    numbers = [number for number, _ in volumes]
    expected = list(range(1, numbers[-1] + 1))
    if numbers != expected:
        missing = sorted(set(expected) - set(numbers))
        raise RuntimeError(
            "La Release está incompleta. Faltan volúmenes RAR: "
            + ", ".join(f"{number:03d}" for number in missing[:20])
        )

    return [asset for _, asset in volumes]


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        while True:
            chunk = stream.read(BUFFER_SIZE)
            if not chunk:
                break
            digest.update(chunk)
    return digest.hexdigest()


def download_one(asset: dict) -> tuple[str, bool]:
    name = asset["name"]
    destination = CACHE_DIR / name
    expected_size = int(asset.get("size", 0))
    expected_digest = asset.get("digest", "")

    if destination.is_file() and destination.stat().st_size == expected_size:
        if not expected_digest or expected_digest == f"sha256:{sha256_file(destination)}":
            return name, False

    url = asset.get("browser_download_url")
    if not url:
        raise RuntimeError(f"GitHub no proporcionó una URL de descarga para {name}.")

    temporary = destination.with_name(destination.name + ".download")
    last_error: Exception | None = None

    for attempt in range(1, 4):
        try:
            temporary.unlink(missing_ok=True)
            request = urllib.request.Request(
                url,
                headers={"User-Agent": "Redink-TV-media-restore"},
            )
            with urllib.request.urlopen(request, timeout=180) as response:
                with temporary.open("wb") as output:
                    shutil.copyfileobj(response, output, length=BUFFER_SIZE)

            actual_size = temporary.stat().st_size
            if actual_size != expected_size:
                raise RuntimeError(
                    f"{name}: tamaño incorrecto ({actual_size} de {expected_size} bytes)."
                )

            if expected_digest:
                actual_digest = f"sha256:{sha256_file(temporary)}"
                if actual_digest != expected_digest:
                    raise RuntimeError(f"{name}: no coincide la comprobación SHA-256.")

            temporary.replace(destination)
            return name, True

        except Exception as exc:
            last_error = exc
            temporary.unlink(missing_ok=True)
            if attempt < 3:
                time.sleep(attempt * 2)

    raise RuntimeError(f"No se pudo descargar {name}: {last_error}") from last_error


def download_volumes(assets: list[dict]) -> None:
    CACHE_DIR.mkdir(parents=True, exist_ok=True)
    total_bytes = sum(int(asset.get("size", 0)) for asset in assets)
    log(
        f"Preparando {len(assets)} volúmenes RAR "
        f"({total_bytes / (1024 ** 3):.2f} GiB)."
    )

    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
        futures = [pool.submit(download_one, asset) for asset in assets]
        completed = 0
        downloaded = 0
        for future in concurrent.futures.as_completed(futures):
            name, was_downloaded = future.result()
            completed += 1
            downloaded += int(was_downloaded)
            status = "descargado" if was_downloaded else "ya estaba verificado"
            log(f"[{completed}/{len(assets)}] {name}: {status}.")

    log(f"Descargas verificadas. Nuevos archivos transferidos: {downloaded}.")


def extract_video_members_from_zip(archive_path: Path) -> int:
    extracted = 0
    log(f"Buscando videos dentro de {archive_path.name}...")
    try:
        with zipfile.ZipFile(archive_path) as archive:
            for item in archive.infolist():
                if item.is_dir():
                    continue
                normalized = item.filename.replace("\\", "/")
                name = PurePosixPath(normalized).name
                if (
                    not name
                    or name.startswith(".")
                    or Path(name).suffix.lower() not in VIDEO_EXTENSIONS
                ):
                    continue

                destination = VIDEO_DIR / name
                if destination.exists() and destination.stat().st_size > 0:
                    continue

                temporary = destination.with_name(destination.name + ".extracting")
                temporary.unlink(missing_ok=True)
                with archive.open(item, "r") as source, temporary.open("wb") as target:
                    shutil.copyfileobj(source, target, length=BUFFER_SIZE)

                if temporary.stat().st_size > 0:
                    temporary.replace(destination)
                    extracted += 1
                else:
                    temporary.unlink(missing_ok=True)
    except (zipfile.BadZipFile, OSError, RuntimeError) as exc:
        raise RuntimeError(f"No se pudo extraer el ZIP {archive_path}: {exc}") from exc

    return extracted


def flatten_video_folders() -> None:
    for source in sorted(VIDEO_DIR.rglob("*")):
        if not source.is_file() or source.parent == VIDEO_DIR:
            continue
        if source.suffix.lower() not in VIDEO_EXTENSIONS:
            continue

        destination = VIDEO_DIR / source.name
        if destination.exists():
            source.unlink(missing_ok=True)
        else:
            shutil.move(str(source), str(destination))

    for folder in sorted(
        (path for path in VIDEO_DIR.rglob("*") if path.is_dir()),
        key=lambda path: len(path.parts),
        reverse=True,
    ):
        try:
            folder.rmdir()
        except OSError:
            pass


def extract_release(assets: list[dict]) -> None:
    extractor = ensure_7zip()
    first_volume = CACHE_DIR / assets[0]["name"]
    if not first_volume.is_file():
        raise RuntimeError(f"No se encontró el primer volumen: {first_volume.name}")

    # Check that this 7-Zip installation can read RAR before extracting.
    probe = subprocess.run(
        [extractor, "l", str(first_volume)],
        cwd=str(CACHE_DIR),
        stdout=subprocess.DEVNULL,
        stderr=subprocess.PIPE,
        text=True,
        check=False,
    )
    if probe.returncode != 0 and sys.platform.startswith("linux"):
        log("El 7-Zip instalado no tiene soporte RAR; instalando el complemento...")
        install_linux_7zip()
        extractor = ensure_7zip()
        probe = subprocess.run(
            [extractor, "l", str(first_volume)],
            cwd=str(CACHE_DIR),
            stdout=subprocess.DEVNULL,
            stderr=subprocess.PIPE,
            text=True,
            check=False,
        )

    if probe.returncode != 0:
        details = (probe.stderr or "").strip()
        raise RuntimeError(
            "7-Zip no pudo leer el primer volumen RAR. "
            "Verificá que todos los volúmenes estén publicados. " + details[-1000:]
        )

    VIDEO_DIR.mkdir(parents=True, exist_ok=True)
    log("Extrayendo el conjunto RAR en videos/; 7-Zip enlaza los volúmenes automáticamente.")
    command = [
        extractor,
        "x",
        "-y",
        "-aos",
        f"-o{VIDEO_DIR}",
        str(first_volume),
    ]
    result = subprocess.run(command, cwd=str(CACHE_DIR), check=False)
    if result.returncode != 0:
        raise RuntimeError(
            f"7-Zip terminó con código {result.returncode}. "
            "Los volúmenes descargados se conservaron para poder reintentar."
        )

    # Some multipart RARs contain a ZIP rather than loose video files.
    nested_zips = sorted(
        path for path in VIDEO_DIR.rglob("*")
        if path.is_file() and path.suffix.lower() == ".zip"
    )
    for nested_zip in nested_zips:
        extracted = extract_video_members_from_zip(nested_zip)
        log(f"{extracted} video(s) recuperado(s) de {nested_zip.name}.")
        nested_zip.unlink(missing_ok=True)

    flatten_video_folders()

    available = count_videos()
    if available == 0:
        raise RuntimeError(
            "La extracción terminó, pero no se encontraron videos compatibles "
            "(.mp4, .m4v, .webm, .ogv, .ogg o .avi) dentro de la Release."
        )

    CACHE_DIR.mkdir(parents=True, exist_ok=True)
    MARKER.write_text(
        json.dumps(
            {
                "repository": REPOSITORY,
                "tag": TAG,
                "volume_count": len(assets),
                "video_count_after_restore": available,
            },
            ensure_ascii=False,
            indent=2,
        ) + "\n",
        encoding="utf-8",
    )

    # Free the temporary ~4.9 GiB after a successful extraction.
    for asset in assets:
        (CACHE_DIR / asset["name"]).unlink(missing_ok=True)

    log(f"Biblioteca restaurada: {available} video(s) disponibles en videos/.")
    log("Los volúmenes temporales se eliminaron; no se volverán a descargar en este entorno.")


def main() -> int:
    VIDEO_DIR.mkdir(parents=True, exist_ok=True)

    if MARKER.is_file() and count_videos() > 0:
        log(f"Biblioteca ya restaurada ({count_videos()} video(s)); se omite la descarga.")
        return 0

    log(f"Consultando la Release {TAG} de {REPOSITORY}...")
    assets = fetch_release_assets()
    if not assets:
        log("No hay volúmenes RAR publicados en la Release; se continúa con los videos locales.")
        return 0

    download_volumes(assets)
    extract_release(assets)
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as error:
        print(f"ERROR al restaurar la biblioteca multimedia: {error}", file=sys.stderr)
        raise SystemExit(1)
