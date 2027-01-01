#!/usr/bin/env python3
"""Refresh titles for the YouTube reference links using YouTube's public oEmbed metadata."""
from __future__ import annotations

import json
import urllib.error
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path

ROOT = Path(__file__).resolve().parent
OUTPUT = ROOT / "youtube-links.txt"

# Keep the user's original order and original watch/Shorts URLs.
VIDEOS = [
    {"id": "Miq7n6VpOPk", "url": "https://www.youtube.com/watch?v=Miq7n6VpOPk&sttick=0",
     "known_title": "Rick And Morty Interdimensional Tiktok | Sora 2"},
    {"id": "qDl5DeTKLjI", "url": "https://www.youtube.com/shorts/qDl5DeTKLjI",
     "known_title": "Súper Carlos 64 #shorts #humor"},
    {"id": "qSvC_mB7zoU", "url": "https://www.youtube.com/watch?v=qSvC_mB7zoU",
     "known_title": "Lego Batman La Pelicula: No No No No"},
    {"id": "dNJdJIwCF_Y", "url": "https://www.youtube.com/watch?v=dNJdJIwCF_Y",
     "known_title": "Fresh Guacamole by PES | Oscar Nominated Short"},
    {"id": "d0mWPwsa2ec", "url": "https://www.youtube.com/watch?v=d0mWPwsa2ec",
     "known_title": "SpiderPapu es MALVADO [ Fandub Español ]"},
    {"id": "vThOpUjwswg", "url": "https://www.youtube.com/watch?v=vThOpUjwswg",
     "known_title": "NEGAS - Plantas vs Zombies"},
    {"id": "oyioFm719zg", "url": "https://www.youtube.com/watch?v=oyioFm719zg",
     "known_title": "LA DESESPERACION DE FOXY !! - Video Reaccion | Fernanfloo"},
    {"id": "z6xSt6m9QZU", "url": "https://www.youtube.com/shorts/z6xSt6m9QZU",
     "known_title": "el papá rata de tu amigo"},
    {"id": "vGeDHGly7Go", "url": "https://www.youtube.com/watch?v=vGeDHGly7Go",
     "known_title": "CHAVALES ESTOY BUSCANDO A HOMER #homersimpson #españa #comedyshorts"},
]


def fetch_title(video_id: str) -> str | None:
    """Return the public title from YouTube oEmbed, or None if unavailable."""
    watch_url = f"https://www.youtube.com/watch?v={video_id}"
    endpoint = "https://www.youtube.com/oembed?url=" + urllib.parse.quote(watch_url, safe="") + "&format=json"
    request = urllib.request.Request(
        endpoint,
        headers={"User-Agent": "NeaveTV-Metadata/1.0 (+public oEmbed title lookup)"},
    )
    try:
        with urllib.request.urlopen(request, timeout=8) as response:
            data = json.loads(response.read().decode("utf-8"))
        title = data.get("title")
        return title.strip() if isinstance(title, str) and title.strip() else None
    except (OSError, ValueError, urllib.error.URLError, TimeoutError):
        return None


def clean_title(value: str) -> str:
    # Keep the title on one line and preserve its wording.
    return " ".join(value.split())


def main() -> int:
    titles: dict[str, str | None] = {}
    with ThreadPoolExecutor(max_workers=5) as pool:
        futures = {pool.submit(fetch_title, item["id"]): item["id"] for item in VIDEOS}
        for future in as_completed(futures):
            video_id = futures[future]
            try:
                titles[video_id] = future.result()
            except Exception:
                titles[video_id] = None

    lines = [
        "# Catálogo de enlaces de YouTube para Neave TV.",
        "# Formato TSV: TÍTULO<TAB>URL (se conserva el título original)",
        "# Los títulos públicos se actualizan automáticamente con YouTube oEmbed al iniciar ./start.sh.",
        "# Si un video es privado, no permite inserción o la consulta no responde, se conserva un rótulo pendiente.",
        "",
    ]
    resolved = 0
    for item in VIDEOS:
        title = titles.get(item["id"]) or item.get("known_title")
        if title:
            resolved += 1
            label = clean_title(title)
        else:
            label = f"Título pendiente de consulta ({item['id']})"
        lines.append(f"{label}\t{item['url']}")

    OUTPUT.write_text("\n".join(lines) + "\n", encoding="utf-8")
    pending = len(VIDEOS) - resolved
    print(f"Catálogo actualizado: {OUTPUT.name}")
    print(f"Títulos obtenidos/verificados: {resolved}/{len(VIDEOS)}")
    if pending:
        print(f"Pendientes: {pending}. Se volverán a consultar en el próximo inicio con Internet.")
    for item in VIDEOS:
        title = titles.get(item["id"]) or item.get("known_title") or f"Título pendiente ({item['id']})"
        print(f"  - {title}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
