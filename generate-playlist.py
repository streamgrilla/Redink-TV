#!/usr/bin/env python3
"""Build videos.json from supported video files in ./videos."""
from __future__ import annotations
import json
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



def main() -> None:
    VIDEO_DIR.mkdir(parents=True, exist_ok=True)
    items = []
    for path in sorted(VIDEO_DIR.iterdir(), key=lambda p: p.name.casefold()):
        if not path.is_file() or path.suffix.lower() not in SUPPORTED or path.name.startswith("."):
            continue
        # URL-encode spaces and non-ASCII characters while preserving the folder separator.
        item = {
            # Use the exact filename (including extension) as the channel label.
            "title": path.name,
            "file": "videos/" + quote(path.name, safe=""),
        }
        item.update(ATTRIBUTION.get(path.name, {}))
        items.append(item)

    OUTPUT.write_text(json.dumps(items, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"Lista generada: {OUTPUT.name} ({len(items)} video(s) detectado(s)).")
    for item in items:
        print(f"  - {item['title']}  ←  {Path(item['file']).name}")
    if not items:
        print("  La carpeta videos/ está vacía. Agregá MP4, M4V, WebM, OGV u OGG.")


if __name__ == "__main__":
    main()
