#!/usr/bin/env python3
"""Build videos.json from supported video files in ./videos, including subfolders."""
from __future__ import annotations

import json
import sys
from pathlib import Path
from urllib.parse import quote

ROOT = Path(__file__).resolve().parent
VIDEO_DIR = ROOT / "videos"
OUTPUT = ROOT / "videos.json"
SUPPORTED = {".mp4", ".m4v", ".webm", ".ogv", ".ogg"}

# Attribution for the sample videos included by download-videos.sh.
ATTRIBUTION = {
    "big-buck-bunny.webm": {
        "creator": "Blender Foundation", "license": "CC BY 3.0",
        "source": "https://commons.wikimedia.org/wiki/File:Big_Buck_Bunny_with_VTT_acid_test.webm",
        "licenseUrl": "https://creativecommons.org/licenses/by/3.0/"
    },
    "wing-it.webm": {
        "creator": "Blender Studio", "license": "CC BY 4.0",
        "source": "https://commons.wikimedia.org/wiki/File:WING_IT!_-_Blender_Open_Movie-full_movie.webm",
        "licenseUrl": "https://creativecommons.org/licenses/by/4.0/"
    },
    "not-broken.webm": {
        "creator": "MinorMedia", "license": "CC BY 4.0",
        "source": "https://commons.wikimedia.org/wiki/File:Commons_challenge.webm",
        "licenseUrl": "https://creativecommons.org/licenses/by/4.0/"
    },
    "stop-motion-2011.webm": {
        "creator": "VGuillevic", "license": "CC BY 3.0",
        "source": "https://commons.wikimedia.org/wiki/File:Stop_Motion_--_2011_(5_days_of_work).webm",
        "licenseUrl": "https://creativecommons.org/licenses/by/3.0/"
    },
    "mural-stopmotion.webm": {
        "creator": "karolien soete", "license": "CC BY 3.0",
        "source": "https://commons.wikimedia.org/wiki/File:Mural-stopmotion.webm",
        "licenseUrl": "https://creativecommons.org/licenses/by/3.0/"
    },
}


def safe_print(message: str) -> None:
    """Avoid Windows console encoding errors when filenames contain Unicode."""
    try:
        print(message, flush=True)
    except UnicodeEncodeError:
        encoding = getattr(sys.stdout, "encoding", None) or "utf-8"
        safe = message.encode(encoding, errors="replace").decode(encoding, errors="replace")
        print(safe, flush=True)


def main() -> None:
    VIDEO_DIR.mkdir(parents=True, exist_ok=True)
    items = []

    # Recursively include supported playable formats, not just the root of videos/.
    video_files = sorted(
        (
            path for path in VIDEO_DIR.rglob("*")
            if path.is_file()
            and path.suffix.lower() in SUPPORTED
            and not path.name.startswith(".")
        ),
        key=lambda path: path.relative_to(VIDEO_DIR).as_posix().casefold(),
    )

    for path in video_files:
        relative = path.relative_to(VIDEO_DIR).as_posix()
        item = {
            # Keep the exact filename as the channel label.
            "title": path.name,
            # Preserve directory separators, but URL-encode spaces and special characters.
            "file": "videos/" + quote(relative, safe="/"),
        }
        item.update(ATTRIBUTION.get(path.name, {}))
        items.append(item)

    OUTPUT.write_text(
        json.dumps(items, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )

    safe_print(f"Lista generada: {OUTPUT.name} ({len(items)} video(s) detectado(s)).")
    for item in items:
        safe_print(f"  - {item['title']} -> {item['file']}")

    # AVI is intentionally not listed: Chromium does not reliably play AVI containers.
    remaining_avi = sum(
        1 for path in VIDEO_DIR.rglob("*")
        if path.is_file() and path.suffix.lower() == ".avi"
        and not path.name.startswith(".")
    )
    if remaining_avi:
        safe_print(
            f"Advertencia: quedan {remaining_avi} AVI sin convertir. "
            "Ejecutá python3 prepare-videos.py para generar sus MP4."
        )

    if not items:
        safe_print("La biblioteca no contiene videos reproducibles. Revisá videos/ y la conversión AVI.")


if __name__ == "__main__":
    main()
